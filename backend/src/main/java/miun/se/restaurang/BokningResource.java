package miun.se.restaurang;

import jakarta.annotation.Resource;
import jakarta.inject.Inject;
import jakarta.json.Json;
import jakarta.json.JsonArray;
import jakarta.json.JsonNumber;
import jakarta.json.JsonObject;
import jakarta.json.JsonObjectBuilder;
import jakarta.json.JsonString;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import miun.se.restaurang.notification.BookingConfirmationService;
import miun.se.restaurang.notification.BookingConfirmationService.Booking;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Time;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;

/**
 * Bordsbokningar. Kundsidan skapar bokningar (POST bokningar). Servitrisappen läser dagens
 * bokningar (GET bokningar) och markerar dem som placerade vid ett bord (POST bokningar/{id}/placera).
 * Listan visar inte gästernas mejl eller telefon, eftersom bokningar inte kräver inloggning.
 */
@Path("bokningar")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class BokningResource {
    private static final Logger LOG = Logger.getLogger(BokningResource.class.getName());
    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final Pattern PHONE = Pattern.compile("^[+0-9][0-9 \\-]{5,19}$");
    /** Sällskap över 10 personer ringer restaurangen. */
    private static final int MAX_GUESTS = 10;
    private static final LocalTime FIRST_TIME = LocalTime.of(11, 0);
    private static final LocalTime LAST_TIME = LocalTime.of(22, 0);

    @Resource(lookup = "jdbc/database")
    private DataSource database;

    @Inject
    private BookingConfirmationService confirmations;

    @POST
    public Response create(JsonObject request) {
        if (request == null) throw error(400, "Bokningen saknas.");
        String name = text(request, "namn", 100, true);
        String email = text(request, "epost", 150, false);
        String phone = text(request, "telefon", 30, false);
        String message = text(request, "meddelande", 500, false);
        if (email == null && phone == null) throw error(400, "Ange mejladress eller telefonnummer.");
        if (email != null && !EMAIL.matcher(email).matches()) throw error(400, "Mejladressen är ogiltig.");
        if (phone != null && !PHONE.matcher(phone).matches()) throw error(400, "Telefonnumret är ogiltigt.");

        LocalDate date = date(text(request, "datum", 10, true));
        if (date.isBefore(LocalDate.now())) throw error(400, "Datumet har redan varit.");
        if (date.isAfter(LocalDate.now().plusMonths(6))) throw error(400, "Det går bara att boka sex månader framåt.");
        LocalTime time = time(text(request, "tid", 5, true));
        if (time.isBefore(FIRST_TIME) || time.isAfter(LAST_TIME)) throw error(400, "Tiden ligger utanför öppettiderna.");
        if (date.equals(LocalDate.now()) && time.isBefore(LocalTime.now())) throw error(400, "Tiden har redan varit.");
        int guests = guests(request);

        JsonObject saved = run(connection -> {
            try (var statement = connection.prepareStatement("""
                    INSERT INTO bokningar (namn,epost,telefon,datum,tid,antal,meddelande)
                    VALUES (?,?,?,?,?,?,?)
                    """, Statement.RETURN_GENERATED_KEYS)) {
                statement.setString(1, name);
                statement.setString(2, email);
                statement.setString(3, phone);
                statement.setDate(4, Date.valueOf(date));
                statement.setTime(5, Time.valueOf(time));
                statement.setInt(6, guests);
                statement.setString(7, message);
                statement.executeUpdate();
                try (var keys = statement.getGeneratedKeys()) {
                    keys.next();
                    return find(connection, keys.getInt(1));
                }
            }
        });

        // Först nu är bokningen sparad och databasanslutningen stängd.
        // Om Payara inte kan starta bakgrundsjobbet gäller bokningen ändå.
        int id = saved.getInt("id");
        try {
            confirmations.schedule(new Booking(id, name, date, time, guests), email, phone);
        } catch (RuntimeException failure) {
            LOG.log(Level.WARNING, "Kunde inte köa bekräftelsen för bokning {0}.", id);
        }
        return Response.status(201).entity(saved).build();
    }

    /** Bokningar för ett datum (standard i dag), utom avbokade. */
    @GET
    public JsonArray list(@QueryParam("datum") String dateText) {
        LocalDate date = dateText == null || dateText.isBlank() ? LocalDate.now() : date(dateText);
        return run(connection -> {
            var result = Json.createArrayBuilder();
            try (var statement = connection.prepareStatement("""
                    SELECT * FROM bokningar WHERE datum=? AND status <> 'AVBOKAD' ORDER BY tid, id
                    """)) {
                statement.setDate(1, Date.valueOf(date));
                try (var rows = statement.executeQuery()) {
                    while (rows.next()) result.add(json(rows));
                }
            }
            return result.build();
        });
    }

    /** Servitrisen har satt gästerna vid ett bord. Besöket öppnas med POST bord/{nr}/besok först. */
    @POST
    @Path("{id}/placera")
    public JsonObject place(@PathParam("id") int id, JsonObject request) {
        if (request == null || !(request.get("bordNr") instanceof JsonNumber table)) {
            throw error(400, "bordNr saknas.");
        }
        Integer visitId = request.get("besokId") instanceof JsonNumber visit ? visit.intValue() : null;
        return run(connection -> {
            find(connection, id);
            try (var statement = connection.prepareStatement("""
                    UPDATE bokningar SET status='PLACERAD', bord_nr=?, besok_id=? WHERE id=?
                    """)) {
                statement.setInt(1, table.intValue());
                if (visitId == null) statement.setNull(2, java.sql.Types.INTEGER);
                else statement.setInt(2, visitId);
                statement.setInt(3, id);
                statement.executeUpdate();
            } catch (SQLException failure) {
                if ("23000".equals(failure.getSQLState())) throw error(400, "Bordet eller besöket finns inte.");
                throw failure;
            }
            return find(connection, id);
        });
    }

    @POST
    @Path("{id}/avboka")
    public JsonObject cancel(@PathParam("id") int id) {
        return run(connection -> {
            find(connection, id);
            try (var statement = connection.prepareStatement("UPDATE bokningar SET status='AVBOKAD' WHERE id=?")) {
                statement.setInt(1, id);
                statement.executeUpdate();
            }
            return find(connection, id);
        });
    }

    private static JsonObject find(Connection connection, int id) throws SQLException {
        try (var statement = connection.prepareStatement("SELECT * FROM bokningar WHERE id=?")) {
            statement.setInt(1, id);
            try (var rows = statement.executeQuery()) {
                if (!rows.next()) throw error(404, "Bokningen finns inte.");
                return json(rows);
            }
        }
    }

    private static JsonObject json(ResultSet row) throws SQLException {
        JsonObjectBuilder data = Json.createObjectBuilder()
                .add("id", row.getInt("id"))
                .add("namn", row.getString("namn"))
                .add("datum", row.getDate("datum").toLocalDate().toString())
                .add("tid", row.getTime("tid").toLocalTime().toString().substring(0, 5))
                .add("antal", row.getInt("antal"))
                .add("status", row.getString("status"));
        nullable(data, "meddelande", row.getString("meddelande"));
        int table = row.getInt("bord_nr");
        if (row.wasNull()) data.addNull("bordNr");
        else data.add("bordNr", table);
        return data.build();
    }

    private static void nullable(JsonObjectBuilder builder, String key, String value) {
        if (value == null) builder.addNull(key);
        else builder.add(key, value);
    }

    private static String text(JsonObject object, String key, int max, boolean required) {
        if (!object.containsKey(key) || object.isNull(key)) {
            if (required) throw error(400, "Fältet " + key + " saknas.");
            return null;
        }
        if (!(object.get(key) instanceof JsonString string)) throw error(400, "Ogiltigt fält: " + key);
        String value = string.getString().trim();
        if (value.isEmpty()) {
            if (required) throw error(400, "Fältet " + key + " saknas.");
            return null;
        }
        if (value.length() > max) throw error(400, "Fältet " + key + " är för långt.");
        return value;
    }

    private static int guests(JsonObject request) {
        if (!(request.get("antal") instanceof JsonNumber number) || !number.isIntegral()) {
            throw error(400, "Antal gäster saknas.");
        }
        int guests = number.intValue();
        if (guests < 1 || guests > MAX_GUESTS) {
            throw error(400, "Sällskap över " + MAX_GUESTS + " personer bokar via telefon.");
        }
        return guests;
    }

    private static LocalDate date(String value) {
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException e) {
            throw error(400, "Ogiltigt datum.");
        }
    }

    private static LocalTime time(String value) {
        try {
            return LocalTime.parse(value);
        } catch (DateTimeParseException e) {
            throw error(400, "Ogiltig tid.");
        }
    }

    private <T> T run(SqlOperation<T> operation) {
        try (var connection = database.getConnection()) {
            return operation.run(connection);
        } catch (SQLException failure) {
            LOG.log(Level.SEVERE, "Kunde inte hantera bokningen", failure);
            throw error(500, "Databasanropet misslyckades.");
        }
    }

    private static WebApplicationException error(int status, String message) {
        return new WebApplicationException(Response.status(status).type(MediaType.APPLICATION_JSON)
                .entity(Json.createObjectBuilder().add("message", message).add("error", message).build()).build());
    }

    @FunctionalInterface
    private interface SqlOperation<T> {
        T run(Connection connection) throws SQLException;
    }
}
