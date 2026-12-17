package miun.se.restaurang;

import jakarta.annotation.Resource;
import jakarta.json.*;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.*;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.TreeSet;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

@Path("/")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class BestallningResource {
    private static final Logger LOG = Logger.getLogger(BestallningResource.class.getName());

    @Resource(lookup = "jdbc/database")
    private DataSource database;

    @GET
    @Path("bord")
    public JsonArray tables() {
        return read(connection -> {
            var readyFood = readyFoodByVisit(connection);
            var result = Json.createArrayBuilder();
            try (var statement = connection.prepareStatement("""
                    SELECT b.nr, b.platser, v.* FROM bord b
                    LEFT JOIN bordsbesok v ON v.aktivt_bord=b.nr ORDER BY b.nr
                    """); var rows = statement.executeQuery()) {
                while (rows.next()) {
                    var table = Json.createObjectBuilder().add("bordNr", rows.getInt("nr"))
                            .add("platser", rows.getInt("platser"));
                    var ready = Json.createArrayBuilder();
                    if (rows.getInt("id") == 0) {
                        table.addNull("besok");
                    } else {
                        table.add("besok", visit(rows));
                        readyFood.getOrDefault(rows.getInt("id"), List.of()).forEach(ready::add);
                    }
                    // Rätter som köket har tryckt klar men som servitrisen inte har hämtat än.
                    result.add(table.add("klarMat", ready));
                }
            }
            return result.build();
        });
    }

    /** Servitrisen har hämtat maten: bordet slutar visa "Needs attention". */
    @POST
    @Path("besok/{besokId}/hamtat")
    public Response pickedUp(@PathParam("besokId") int visitId) {
        return transaction(connection -> {
            requireVisit(connection, visitId, true);
            try (var statement = connection.prepareStatement("""
                    UPDATE kokslappar t JOIN bestallningar o ON o.id=t.bestallning_id
                    SET t.hamtad_tid=CURRENT_TIMESTAMP(6)
                    WHERE o.besok_id=? AND t.status='KLAR' AND t.hamtad_tid IS NULL
                    """)) {
                statement.setInt(1, visitId);
                statement.executeUpdate();
            }
            return Response.noContent().build();
        });
    }

    private static java.util.Map<Integer, List<String>> readyFoodByVisit(Connection connection) throws SQLException {
        var result = new java.util.HashMap<Integer, List<String>>();
        try (var statement = connection.prepareStatement("""
                SELECT v.id AS besok_id, r.antal, r.namn
                FROM bordsbesok v JOIN bestallningar o ON o.besok_id=v.id
                JOIN kokslappar t ON t.bestallning_id=o.id
                JOIN bestallningsrader r ON r.bestallning_id=o.id AND t.rattgang =
                    CASE r.kategori WHEN 'Förrätt' THEN 'FORRATT'
                        WHEN 'Varmrätt' THEN 'HUVUDRATT' WHEN 'Efterrätt' THEN 'EFTERRATT' END
                WHERE v.aktivt_bord IS NOT NULL AND t.status='KLAR' AND t.hamtad_tid IS NULL
                ORDER BY t.klar_tid, r.id
                """); var rows = statement.executeQuery()) {
            while (rows.next()) {
                result.computeIfAbsent(rows.getInt("besok_id"), id -> new ArrayList<>())
                        .add(rows.getInt("antal") + " × " + rows.getString("namn"));
            }
        }
        return result;
    }

    @GET
    @Path("bord/{bordNr}/aktivt-besok")
    public Response activeVisit(@PathParam("bordNr") int table) {
        return read(connection -> {
            requireTable(connection, table, false);
            var active = findActive(connection, table, false);
            return active == null ? Response.noContent().build() : Response.ok(active).build();
        });
    }

    @POST
    @Path("bord/{bordNr}/besok")
    public Response openVisit(@PathParam("bordNr") int table, JsonObject request) {
        var name = optionalString(request, "gastnamn", 100);
        int guests = request == null || !request.containsKey("gastantal") ? 1 :
                integer(request, "gastantal", 1, 100, "Ogiltigt gästantal.");
        return transaction(connection -> {
            requireTable(connection, table, true);
            var active = findActive(connection, table, true);
            if (active != null) return Response.ok(active).build();
            int id;
            try (var statement = connection.prepareStatement(
                    "INSERT INTO bordsbesok (bord_nr,gastnamn,gastantal) VALUES (?,?,?)",
                    Statement.RETURN_GENERATED_KEYS)) {
                statement.setInt(1, table);
                statement.setString(2, name);
                statement.setInt(3, guests);
                id = insertId(statement);
            }
            return Response.status(201).entity(requireVisit(connection, id, true)).build();
        });
    }

    @POST
    @Path("besok/{besokId}/bestallningar")
    public Response createOrder(@PathParam("besokId") int visitId, JsonObject request) {
        String requestId = requestId(request);
        String content = fingerprint(visitId, request);

        return transaction(connection -> {
            StoredRequest stored = lockRequest(connection, requestId, content);
            if (stored.orderId() != null) {
                if (!sameContent(stored.content(), content, visitId, request)) {
                    throw conflict("REQUEST_ID_CONFLICT", "Request-id används redan för en annan beställning.");
                }
                return Response.ok(orders(connection, visitId, stored.orderId()).getJsonObject(0)).build();
            }

            JsonObject visit = requireVisit(connection, visitId, true);
            if (!visit.isNull("avslutadTid")) throw conflict("VISIT_CLOSED", "Besöket är avslutat. Raderna har inte skickats.");
            List<DraftLine> drafts = draftLines(request);

            int orderId;
            try (var insert = connection.prepareStatement(
                    "INSERT INTO bestallningar (bord_nr,besok_id) VALUES (?,?)", Statement.RETURN_GENERATED_KEYS)) {
                insert.setInt(1, visit.getInt("bordNr"));
                insert.setInt(2, visitId);
                orderId = insertId(insert);
            }
            var courses = new LinkedHashSet<String>();
            for (var line : drafts) {
                String category = insertLine(connection, orderId, line);
                String course = switch (category) {
                    case "Dryck" -> null;
                    case "Förrätt" -> "FORRATT";
                    case "Varmrätt" -> "HUVUDRATT";
                    case "Efterrätt" -> "EFTERRATT";
                    default -> throw error(400, "Rättens kategori stöds inte.");
                };
                if (course != null) courses.add(course);
            }
            try (var insert = connection.prepareStatement(
                    "INSERT INTO kokslappar (id,bestallning_id,rattgang) VALUES (?,?,?)")) {
                for (String course : courses) {
                    insert.setString(1, orderId + "-" + course);
                    insert.setInt(2, orderId);
                    insert.setString(3, course);
                    insert.executeUpdate();
                }
            }
            try (var update = connection.prepareStatement(
                    "UPDATE bestallningsanrop SET bestallning_id=? WHERE request_id=?")) {
                update.setInt(1, orderId);
                update.setString(2, requestId);
                update.executeUpdate();
            }
            return Response.status(201).entity(orders(connection, visitId, orderId).getJsonObject(0)).build();
        });
    }

    @GET
    @Path("besok/{besokId}/bestallningar")
    public JsonObject bill(@PathParam("besokId") int visitId) {
        return transaction(connection -> {
            var visit = requireVisit(connection, visitId, false);
            var orders = orders(connection, visitId, null);
            long total = 0;
            for (JsonObject order : orders.getValuesAs(JsonObject.class)) {
                for (JsonObject line : order.getJsonArray("rader").getValuesAs(JsonObject.class)) {
                    total += (long) line.getInt("antal") * line.getInt("enhetspris");
                }
            }
            return Json.createObjectBuilder().add("besok", visit).add("bestallningar", orders)
                    .add("total", total).add("oppnaKokslappar", openTickets(connection, visitId)).build();
        });
    }

    @POST
    @Path("besok/{besokId}/avsluta")
    public Response closeVisit(@PathParam("besokId") int visitId) {
        return transaction(connection -> {
            var visit = requireVisit(connection, visitId, true);
            if (!visit.isNull("avslutadTid")) return Response.noContent().build();
            if (openTickets(connection, visitId) != 0) {
                throw conflict("OPEN_KITCHEN_TICKETS", "Köket har lappar kvar för besöket.");
            }
            try (var statement = connection.prepareStatement(
                    "UPDATE bordsbesok SET avslutad_tid=CURRENT_TIMESTAMP(6) WHERE id=?")) {
                statement.setInt(1, visitId);
                statement.executeUpdate();
            }
            return Response.noContent().build();
        });
    }

    @GET
    @Path("tickets")
    public Response tickets() {
        return read(connection -> {
            var result = new LinkedHashMap<String, Ticket>();
            try (var statement = connection.prepareStatement("""
                    SELECT t.id AS ticket_id,t.rattgang,t.status AS ticket_status,t.klar_tid,
                           o.id AS order_id,o.bord_nr,o.skapad_tid,r.*
                    FROM kokslappar t JOIN bestallningar o ON o.id=t.bestallning_id
                    JOIN bestallningsrader r ON r.bestallning_id=o.id AND t.rattgang =
                        CASE r.kategori WHEN 'Förrätt' THEN 'FORRATT'
                            WHEN 'Varmrätt' THEN 'HUVUDRATT' WHEN 'Efterrätt' THEN 'EFTERRATT' END
                    ORDER BY o.skapad_tid,o.id,t.id,r.id
                    """); var rows = statement.executeQuery()) {
                while (rows.next()) {
                    String id = rows.getString("ticket_id");
                    Ticket ticket = result.get(id);
                    if (ticket == null) {
                        var data = Json.createObjectBuilder().add("id", id)
                                .add("orderId", rows.getInt("order_id")).add("table", rows.getInt("bord_nr"))
                                .add("course", rows.getString("rattgang")).add("state", rows.getString("ticket_status"));
                        time(data, "orderedAt", rows.getTimestamp("skapad_tid"));
                        time(data, "firedAt", rows.getTimestamp("skapad_tid"));
                        time(data, "doneAt", rows.getTimestamp("klar_tid"));
                        ticket = new Ticket(data, Json.createArrayBuilder());
                        result.put(id, ticket);
                    }
                    ticket.dishes().add(orderLine(rows));
                }
            }
            var list = Json.createArrayBuilder();
            result.values().forEach(ticket -> list.add(ticket.data().add("dishes", ticket.dishes())));
            var cache = new jakarta.ws.rs.core.CacheControl();
            cache.setNoStore(true);
            return Response.ok(list.build()).cacheControl(cache).build();
        });
    }

    @POST
    @Path("tickets/{ticketId}/done")
    public Response markDone(@PathParam("ticketId") String ticketId) {
        return read(connection -> {
            try (var statement = connection.prepareStatement("""
                    UPDATE kokslappar SET status='KLAR', klar_tid=COALESCE(klar_tid,CURRENT_TIMESTAMP(6))
                    WHERE id=?
                    """)) {
                statement.setString(1, ticketId);
                if (statement.executeUpdate() == 0) {
                    try (var check = connection.prepareStatement("SELECT id FROM kokslappar WHERE id=?")) {
                        check.setString(1, ticketId);
                        try (var rows = check.executeQuery()) {
                            if (!rows.next()) throw error(404, "Kökslappen finns inte.");
                        }
                    }
                }
            }
            deductInventoryIfOrderDone(connection, ticketId);
            return Response.noContent().build();
        });
    }

    /**
     * När alla lappar i en beställning är klara markeras beställningen GENOMFORD. Databasens
     * trigger drar då av receptens ingredienser från inventariet. Klar-tryckningen är redan sparad,
     * så om lagret inte räcker eller en rätt saknar recept loggas det bara – köket ska aldrig stoppas.
     */
    private static void deductInventoryIfOrderDone(Connection connection, String ticketId) {
        try {
            int orderId;
            try (var statement = connection.prepareStatement("""
                    SELECT t.bestallning_id,
                           (SELECT COUNT(*) FROM kokslappar k
                            WHERE k.bestallning_id=t.bestallning_id AND k.status <> 'KLAR') AS kvar
                    FROM kokslappar t WHERE t.id=?
                    """)) {
                statement.setString(1, ticketId);
                try (var rows = statement.executeQuery()) {
                    if (!rows.next() || rows.getInt("kvar") > 0) return;
                    orderId = rows.getInt("bestallning_id");
                }
            }
            try (var statement = connection.prepareStatement(
                    "UPDATE bestallningar SET status='GENOMFORD' WHERE id=? AND status <> 'GENOMFORD'")) {
                statement.setInt(1, orderId);
                if (statement.executeUpdate() > 0) {
                    LOG.info(() -> "Inventariet har dragits av för beställning " + orderId);
                }
            }
        } catch (SQLException failure) {
            LOG.log(Level.WARNING, "Inventariet kunde inte dras av för kökslapp " + ticketId
                    + ": " + failure.getMessage());
        }
    }

    private static void requireTable(Connection connection, int table, boolean lock) throws SQLException {
        try (var statement = connection.prepareStatement("SELECT nr FROM bord WHERE nr=?" + lock(lock))) {
            statement.setInt(1, table);
            try (var rows = statement.executeQuery()) {
                if (!rows.next()) throw error(404, "Bordet finns inte.");
            }
        }
    }

    private static JsonObject findActive(Connection connection, int table, boolean lock) throws SQLException {
        try (var statement = connection.prepareStatement("SELECT * FROM bordsbesok WHERE aktivt_bord=?" + lock(lock))) {
            statement.setInt(1, table);
            try (var rows = statement.executeQuery()) {
                return rows.next() ? visit(rows) : null;
            }
        }
    }

    private static JsonObject requireVisit(Connection connection, int id, boolean lock) throws SQLException {
        try (var statement = connection.prepareStatement("SELECT * FROM bordsbesok WHERE id=?" + lock(lock))) {
            statement.setInt(1, id);
            try (var rows = statement.executeQuery()) {
                if (!rows.next()) throw error(404, "Besöket finns inte.");
                return visit(rows);
            }
        }
    }

    private static String lock(boolean lock) { return lock ? " FOR UPDATE" : ""; }

    private static JsonObject visit(ResultSet row) throws SQLException {
        var data = Json.createObjectBuilder().add("id", row.getInt("id")).add("bordNr", row.getInt("bord_nr"))
                .add("gastantal", row.getInt("gastantal"));
        nullable(data, "gastnamn", row.getString("gastnamn"));
        time(data, "startadTid", row.getTimestamp("startad_tid"));
        time(data, "avslutadTid", row.getTimestamp("avslutad_tid"));
        return data.build();
    }

    private static StoredRequest lockRequest(Connection connection, String id, String content) throws SQLException {
        try (var statement = connection.prepareStatement("""
                INSERT INTO bestallningsanrop (request_id,innehall) VALUES (?,?)
                ON DUPLICATE KEY UPDATE request_id=bestallningsanrop.request_id
                """)) {
            statement.setString(1, id);
            statement.setString(2, content);
            statement.executeUpdate();
        }
        try (var statement = connection.prepareStatement("""
                SELECT innehall,bestallning_id FROM bestallningsanrop WHERE request_id=? FOR UPDATE
                """)) {
            statement.setString(1, id);
            try (var rows = statement.executeQuery()) {
                if (!rows.next()) throw new SQLException("Beställningsanrop saknas efter låsning.");
                return new StoredRequest(rows.getString("innehall"), rows.getObject("bestallning_id", Integer.class));
            }
        }
    }

    private static String fingerprint(int visitId, JsonObject request) {
        // The UUID is already used as the key. JSON object order is immaterial, but array order is significant.
        JsonObject payload = Json.createObjectBuilder(request).remove("requestId").build();
        String normalized = visitId + ":" + canonical(payload);
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(normalized.getBytes(StandardCharsets.UTF_8));
            return "sha256:" + HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException unavailable) {
            throw new IllegalStateException(unavailable);
        }
    }

    private static JsonValue canonical(JsonValue value) {
        if (value instanceof JsonObject object) {
            var result = Json.createObjectBuilder();
            for (String key : new TreeSet<>(object.keySet())) result.add(key, canonical(object.get(key)));
            return result.build();
        }
        if (value instanceof JsonArray array) {
            var result = Json.createArrayBuilder();
            array.forEach(element -> result.add(canonical(element)));
            return result.build();
        }
        return value;
    }

    private static boolean sameContent(String stored, String fingerprint, int visitId, JsonObject request) {
        if (stored.startsWith("sha256:")) return stored.equals(fingerprint);

        // Orders already saved by the initial deployment used normalized line JSON.
        try {
            var lines = Json.createArrayBuilder();
            draftLines(request).forEach(line -> lines.add(line.json()));
            return stored.equals(Json.createObjectBuilder().add("besokId", visitId).add("rader", lines)
                    .build().toString());
        } catch (WebApplicationException invalidReplay) {
            return false;
        }
    }

    private static int insertId(PreparedStatement insert) throws SQLException {
        insert.executeUpdate();
        try (var keys = insert.getGeneratedKeys()) {
            if (!keys.next()) throw new SQLException("Databasen returnerade inget id.");
            return keys.getInt(1);
        }
    }

    private static String insertLine(Connection connection, int orderId, DraftLine line) throws SQLException {
        try (var select = connection.prepareStatement("""
                SELECT r.namn,r.pris,k.namn AS kategori FROM meny_ratter r
                JOIN meny_kategorier k ON k.id=r.kategori_id WHERE r.id=?
                """); var insert = connection.prepareStatement("""
                INSERT INTO bestallningsrader
                (bestallning_id,ratt_id,namn,kategori,antal,enhetspris,stekgrad,tillbehor,kommentar)
                VALUES (?,?,?,?,?,?,?,?,?)
                """)) {
            select.setInt(1, line.dishId());
            try (var row = select.executeQuery()) {
                if (!row.next() || row.getInt("pris") < 0) throw error(400, "Ogiltig rätt eller pris.");
                requireOption(connection, "ratt_stekgrader", line.dishId(), line.temperature());
                requireOption(connection, "ratt_tillbehor", line.dishId(), line.side());
                String category = row.getString("kategori");
                insert.setInt(1, orderId);
                insert.setInt(2, line.dishId());
                insert.setString(3, row.getString("namn"));
                insert.setString(4, category);
                insert.setInt(5, line.quantity());
                insert.setInt(6, row.getInt("pris"));
                insert.setString(7, line.temperature());
                insert.setString(8, line.side());
                insert.setString(9, line.comment());
                insert.executeUpdate();
                return category;
            }
        }
    }

    private static void requireOption(Connection connection, String table, int dish, String name) throws SQLException {
        if (name == null) return;
        try (var statement = connection.prepareStatement(
                "SELECT namn FROM " + table + " WHERE ratt_id=? AND BINARY namn=BINARY ?")) {
            statement.setInt(1, dish);
            statement.setString(2, name);
            try (var rows = statement.executeQuery()) {
                if (!rows.next()) throw error(400, "Stekgraden eller tillbehöret finns inte för rätten.");
            }
        }
    }

    private static JsonArray orders(Connection connection, int visitId, Integer orderId) throws SQLException {
        var result = new LinkedHashMap<Integer, Ticket>();
        String sql = """
                SELECT o.id AS order_id,o.bord_nr,o.skapad_tid,o.status AS order_status,r.*
                FROM bestallningar o JOIN bestallningsrader r ON r.bestallning_id=o.id WHERE o.besok_id=?
                """ + (orderId == null ? "" : " AND o.id=?") + " ORDER BY o.skapad_tid,o.id,r.id";
        try (var statement = connection.prepareStatement(sql)) {
            statement.setInt(1, visitId);
            if (orderId != null) statement.setInt(2, orderId);
            try (var rows = statement.executeQuery()) {
                while (rows.next()) {
                    int id = rows.getInt("order_id");
                    Ticket order = result.get(id);
                    if (order == null) {
                        var data = Json.createObjectBuilder().add("id", id).add("besokId", visitId)
                                .add("bordNr", rows.getInt("bord_nr")).add("status", rows.getString("order_status"));
                        time(data, "skapadTid", rows.getTimestamp("skapad_tid"));
                        order = new Ticket(data, Json.createArrayBuilder());
                        result.put(id, order);
                    }
                    order.dishes().add(orderLine(rows));
                }
            }
        }
        var orders = Json.createArrayBuilder();
        result.values().forEach(order -> orders.add(order.data().add("rader", order.dishes())));
        return orders.build();
    }

    private static JsonObject orderLine(ResultSet row) throws SQLException {
        var result = Json.createObjectBuilder().add("id", row.getInt("id")).add("rattId", row.getInt("ratt_id"))
                .add("namn", row.getString("namn")).add("kategori", row.getString("kategori"))
                .add("antal", row.getInt("antal")).add("enhetspris", row.getInt("enhetspris"));
        nullable(result, "stekgrad", row.getString("stekgrad"));
        nullable(result, "tillbehor", row.getString("tillbehor"));
        nullable(result, "kommentar", row.getString("kommentar"));
        return result.build();
    }

    private static int openTickets(Connection connection, int visitId) throws SQLException {
        try (var statement = connection.prepareStatement("""
                SELECT COUNT(*) FROM kokslappar t JOIN bestallningar o ON o.id=t.bestallning_id
                WHERE o.besok_id=? AND t.status <> 'KLAR'
                """)) {
            statement.setInt(1, visitId);
            try (var rows = statement.executeQuery()) {
                rows.next();
                return rows.getInt(1);
            }
        }
    }

    private static List<DraftLine> draftLines(JsonObject request) {
        if (!(request.get("rader") instanceof JsonArray lines) || lines.isEmpty() || lines.size() > 25) {
            throw error(400, "Ange 1–25 beställningsrader.");
        }
        var result = new ArrayList<DraftLine>();
        for (var value : lines) {
            if (!(value instanceof JsonObject line)) throw error(400, "Ogiltig beställningsrad.");
            result.add(new DraftLine(integer(line, "rattId", 1, Integer.MAX_VALUE, "Ogiltigt rätt-id."),
                    integer(line, "antal", 1, 99, "Antalet ska vara mellan 1 och 99."),
                    optionalString(line, "stekgrad", 100), optionalString(line, "tillbehor", 100),
                    optionalString(line, "kommentar", 500)));
        }
        return result;
    }

    private static int integer(JsonObject object, String key, int min, int max, String message) {
        if (object.get(key) instanceof JsonNumber number) {
            try {
                int value = number.intValueExact();
                if (value >= min && value <= max) return value;
            } catch (ArithmeticException ignored) {
                // Fractional value or out of range.
            }
        }
        throw error(400, message);
    }

    private static String requestId(JsonObject request) {
        String value = optionalString(request, "requestId", 36);
        if (value != null && value.length() == 36) {
            try {
                String canonical = UUID.fromString(value).toString();
                if (canonical.equalsIgnoreCase(value)) return canonical;
            } catch (IllegalArgumentException ignored) {
                // Not a UUID.
            }
        }
        throw error(400, "requestId ska vara ett UUID.");
    }

    private static String optionalString(JsonObject object, String key, int max) {
        if (object == null || !object.containsKey(key) || object.isNull(key)) return null;
        if (!(object.get(key) instanceof JsonString string) || string.getString().length() > max) {
            throw error(400, "Ogiltigt fält: " + key);
        }
        String value = string.getString();
        return value.isBlank() ? null : value;
    }

    private static void nullable(JsonObjectBuilder builder, String key, String value) {
        if (value == null) builder.addNull(key);
        else builder.add(key, value);
    }

    private static void time(JsonObjectBuilder builder, String key, Timestamp time) {
        if (time == null) builder.addNull(key);
        else builder.add(key, time.toInstant().toEpochMilli());
    }

    private <T> T read(SqlOperation<T> operation) {
        try (var connection = database.getConnection()) {
            return operation.run(connection);
        } catch (SQLException failure) {
            throw databaseError(failure);
        }
    }

    private <T> T transaction(SqlOperation<T> operation) {
        return read(connection -> {
            connection.setAutoCommit(false);
            try {
                T result = operation.run(connection);
                connection.commit();
                return result;
            } catch (SQLException | RuntimeException failure) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackFailure) {
                    failure.addSuppressed(rollbackFailure);
                }
                throw failure;
            }
        });
    }

    private static WebApplicationException databaseError(SQLException error) {
        LOG.log(Level.SEVERE, "Kunde inte hantera besök eller beställning", error);
        return error(500, "Databasanropet misslyckades.");
    }

    private static WebApplicationException conflict(String code, String message) {
        return error(409, code, message);
    }

    private static WebApplicationException error(int status, String message) {
        return error(status, null, message);
    }

    private static WebApplicationException error(int status, String code, String message) {
        var body = Json.createObjectBuilder().add("message", message);
        if (code != null) body.add("code", code);
        return new WebApplicationException(Response.status(status).type(MediaType.APPLICATION_JSON)
                .entity(body.build()).build());
    }

    @FunctionalInterface
    private interface SqlOperation<T> {
        T run(Connection connection) throws SQLException;
    }

    private record StoredRequest(String content, Integer orderId) {}

    private record Ticket(JsonObjectBuilder data, JsonArrayBuilder dishes) {}

    private record DraftLine(int dishId, int quantity, String temperature, String side, String comment) {
        JsonObject json() {
            var value = Json.createObjectBuilder().add("rattId", dishId).add("antal", quantity);
            nullable(value, "stekgrad", temperature);
            nullable(value, "tillbehor", side);
            nullable(value, "kommentar", comment);
            return value.build();
        }
    }
}
