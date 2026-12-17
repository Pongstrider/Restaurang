package miun.se.restaurang.review;

import jakarta.annotation.Resource;
import jakarta.inject.Inject;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriInfo;

import javax.sql.DataSource;
import java.io.IOException;
import java.io.InputStream;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Path("public")
@Produces(MediaType.APPLICATION_JSON)
public class PublicReviewResource {

    private static final int MAX_MULTIPART_BYTES = ReviewImageStore.MAX_UPLOAD_BYTES + 64 * 1024;
    private static final DateTimeFormatter DATE_TIME_FORMAT = DateTimeFormatter.ISO_LOCAL_DATE_TIME;
    private static final String COMMENT_COLUMN = String.valueOf((char) 96) + "comment" + (char) 96;

    @Resource(lookup = "jdbc/database")
    private DataSource dataSource;

    @Inject
    private ReviewImageStore imageStore;

    @GET
    @Path("performances")
    public Response performances(@QueryParam("from") String from,
                                 @QueryParam("to") String to,
                                 @Context UriInfo uriInfo) {
        LocalDateTime fromTime = null;
        LocalDateTime toExclusive = null;
        try {
            if (from != null && !from.isBlank()) {
                fromTime = LocalDate.parse(from).atStartOfDay();
            }
            if (to != null && !to.isBlank()) {
                toExclusive = LocalDate.parse(to).plusDays(1).atStartOfDay();
            }
            if (fromTime != null && toExclusive != null && !fromTime.isBefore(toExclusive)) {
                return error(Response.Status.BAD_REQUEST, "from måste vara samma dag som eller före to.");
            }
        } catch (DateTimeParseException e) {
            return error(Response.Status.BAD_REQUEST, "Ange from och to som YYYY-MM-DD.");
        }

        StringBuilder sql = new StringBuilder(
                "SELECT p.id, p.band_name, p.description, p.starts_at, p.image_path, " +
                        "AVG(r.rating) AS average_rating, COUNT(r.id) AS review_count " +
                        "FROM performances p LEFT JOIN reviews r ON r.performance_id = p.id " +
                        "AND r.review_type = 'MUSIC' AND r.status = 'VISIBLE' WHERE 1 = 1");
        if (fromTime != null) {
            sql.append(" AND p.starts_at >= ?");
        }
        if (toExclusive != null) {
            sql.append(" AND p.starts_at < ?");
        }
        sql.append(" GROUP BY p.id ORDER BY p.starts_at ASC");

        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql.toString())) {
            int parameter = 1;
            if (fromTime != null) {
                statement.setTimestamp(parameter++, Timestamp.valueOf(fromTime));
            }
            if (toExclusive != null) {
                statement.setTimestamp(parameter, Timestamp.valueOf(toExclusive));
            }

            List<Map<String, Object>> result = new ArrayList<>();
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    result.add(performanceDto(rs, uriInfo));
                }
            }
            return Response.ok(result).build();
        } catch (SQLException e) {
            return error(Response.Status.INTERNAL_SERVER_ERROR, "Uppträdandena kunde inte hämtas.");
        }
    }

    @GET
    @Path("performances/{id}/reviews")
    public Response performanceReviews(@PathParam("id") String id, @Context UriInfo uriInfo) {
        long performanceId;
        try {
            performanceId = Long.parseLong(id);
        } catch (NumberFormatException e) {
            return error(Response.Status.BAD_REQUEST, "Uppträdandets id är ogiltigt.");
        }

        try (Connection connection = dataSource.getConnection()) {
            if (!performanceExists(connection, performanceId)) {
                return error(Response.Status.NOT_FOUND, "Uppträdandet hittades inte.");
            }
            return Response.ok(readReviews(connection, "r.performance_id = ? AND r.review_type = 'MUSIC'",
                    statement -> statement.setLong(1, performanceId), uriInfo)).build();
        } catch (SQLException e) {
            return error(Response.Status.INTERNAL_SERVER_ERROR, "Recensionerna kunde inte hämtas.");
        }
    }

    @GET
    @Path("reviews")
    public Response reviews(@QueryParam("type") String type, @Context UriInfo uriInfo) {
        String reviewType = normalizeType(type);
        if (reviewType == null) {
            return error(Response.Status.BAD_REQUEST, "Ange type=FOOD eller type=MUSIC.");
        }

        try (Connection connection = dataSource.getConnection()) {
            return Response.ok(readReviews(connection, "r.review_type = ?",
                    statement -> statement.setString(1, reviewType), uriInfo)).build();
        } catch (SQLException e) {
            return error(Response.Status.INTERNAL_SERVER_ERROR, "Recensionerna kunde inte hämtas.");
        }
    }

    @GET
    @Path("review-target")
    public Response reviewTarget(@QueryParam("type") String type,
                                 @QueryParam("k") String key,
                                 @Context UriInfo uriInfo) {
        String reviewType = normalizeType(type);
        if (reviewType == null || key == null || key.isBlank()) {
            return error(Response.Status.BAD_REQUEST, "Ange en giltig type och QR-nyckel.");
        }

        try (Connection connection = dataSource.getConnection()) {
            if (!keyMatches(connection, reviewType, key)) {
                return error(Response.Status.FORBIDDEN, "QR-koden är ogiltig eller har bytts ut.");
            }
            if ("FOOD".equals(reviewType)) {
                Map<String, Object> target = new LinkedHashMap<>();
                target.put("type", "FOOD");
                target.put("performanceId", null);
                target.put("bandName", null);
                target.put("startsAt", null);
                target.put("acceptingReviews", true);
                return Response.ok(target).build();
            }

            LocalDateTime now = LocalDateTime.now();
            Performance target = findFirstPerformance(connection, now, now.plusHours(1), true);
            if (target == null) {
                target = findFirstPerformance(connection, now.minusHours(24), now, false);
            }
            boolean accepting = target != null;
            if (target == null) {
                target = findNextPerformance(connection, now);
            }
            if (target == null) {
                return error(Response.Status.NOT_FOUND, "Det finns inget uppträdande att recensera.");
            }

            Map<String, Object> response = new LinkedHashMap<>();
            response.put("type", "MUSIC");
            response.put("performanceId", target.id());
            response.put("bandName", target.bandName());
            response.put("description", target.description());
            response.put("startsAt", DATE_TIME_FORMAT.format(target.startsAt()));
            response.put("imagePath", imageUrl(uriInfo, target.imagePath()));
            response.put("acceptingReviews", accepting);
            return Response.ok(response).build();
        } catch (SQLException e) {
            return error(Response.Status.INTERNAL_SERVER_ERROR, "Recensionsmålet kunde inte hämtas.");
        }
    }

    @POST
    @Path("reviews")
    @Consumes(MediaType.MULTIPART_FORM_DATA)
    public Response createReview(InputStream body,
                                 @Context HttpHeaders headers,
                                 @Context HttpServletRequest request,
                                 @Context UriInfo uriInfo) {
        MultipartFormData form;
        try {
            form = MultipartFormData.parse(body, headers.getHeaderString("Content-Type"), MAX_MULTIPART_BYTES);
        } catch (MultipartFormData.PayloadTooLargeException e) {
            return error(413, "Bilden får vara högst 5 MB.");
        } catch (IllegalArgumentException | IOException e) {
            return error(Response.Status.BAD_REQUEST, e.getMessage() == null
                    ? "Formuläret kunde inte läsas." : e.getMessage());
        }

        String reviewType = normalizeType(form.field("type"));
        String key = form.field("k");
        if (reviewType == null || key == null || key.isBlank()) {
            return error(Response.Status.BAD_REQUEST, "Ange en giltig typ och QR-nyckel.");
        }
        if (!form.hasField("website") || !form.field("website").isBlank()) {
            return error(Response.Status.BAD_REQUEST, "Formuläret kunde inte godkännas.");
        }

        int rating;
        try {
            rating = Integer.parseInt(form.field("rating"));
        } catch (Exception e) {
            return error(Response.Status.BAD_REQUEST, "Välj ett betyg mellan 1 och 5.");
        }
        if (rating < 1 || rating > 5) {
            return error(Response.Status.BAD_REQUEST, "Välj ett betyg mellan 1 och 5.");
        }

        String comment = form.field("comment");
        if (comment == null) {
            comment = "";
        }
        comment = comment.strip();
        if (comment.codePointCount(0, comment.length()) > 500) {
            return error(Response.Status.BAD_REQUEST, "Kommentaren får vara högst 500 tecken.");
        }

        String guestName = form.field("name");
        if (guestName != null) {
            guestName = guestName.strip();
            if (guestName.isEmpty()) {
                guestName = null;
            } else if (guestName.codePointCount(0, guestName.length()) > 100) {
                return error(Response.Status.BAD_REQUEST, "Namnet får vara högst 100 tecken.");
            }
        }

        MultipartFormData.Part image = form.file("image");
        if (image != null && !image.fileName().isBlank()
                && image.content().length > ReviewImageStore.MAX_UPLOAD_BYTES) {
            return error(413, "Bilden får vara högst 5 MB.");
        }

        String clientIp = request.getRemoteAddr();
        if (clientIp == null || clientIp.isBlank()) {
            clientIp = "unknown";
        }

        String storedFile = null;
        boolean inserted = false;
        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);
            if (!keyMatches(connection, reviewType, key)) {
                return error(Response.Status.FORBIDDEN, "QR-koden är ogiltig eller har bytts ut.");
            }

            Long performanceId = null;
            if ("MUSIC".equals(reviewType)) {
                Performance current = findCurrentPerformance(connection, LocalDateTime.now());
                if (current == null) {
                    return error(Response.Status.CONFLICT, "Recensioner kan skickas från en timme före till 24 timmar efter spelningen.");
                }
                performanceId = current.id();
            }

            String salt = setting(connection, "review_ip_salt");
            if (salt == null || salt.isBlank()) {
                return error(Response.Status.SERVICE_UNAVAILABLE, "Recensionstjänsten är inte initierad.");
            }
            String ipHash = hashIp(clientIp, salt);
            String lockName = "rv:" + ipHash.substring(0, 61);
            if (!acquireLock(connection, lockName)) {
                return error(429, "För många recensioner har skickats från den här anslutningen.");
            }

            try {
                if (countReviewsToday(connection, ipHash) >= 3) {
                    connection.rollback();
                    return error(429, "Du kan skicka högst tre recensioner per dygn.");
                }

                if (image != null && !image.fileName().isBlank() && image.content().length > 0) {
                    ReviewImageStore.StoredImage saved = imageStore.store(image.content());
                    storedFile = saved.fileName();
                }

                String insert = "INSERT INTO reviews (review_type, performance_id, guest_name, rating, " +
                        COMMENT_COLUMN + ", image_path, status, ip_hash) " +
                        "VALUES (?, ?, ?, ?, ?, ?, 'VISIBLE', ?)";
                long reviewId;
                try (PreparedStatement statement = connection.prepareStatement(insert,
                        PreparedStatement.RETURN_GENERATED_KEYS)) {
                    statement.setString(1, reviewType);
                    if (performanceId == null) {
                        statement.setNull(2, java.sql.Types.BIGINT);
                    } else {
                        statement.setLong(2, performanceId);
                    }
                    statement.setString(3, guestName);
                    statement.setInt(4, rating);
                    statement.setString(5, comment.isEmpty() ? null : comment);
                    statement.setString(6, storedFile);
                    statement.setString(7, ipHash);
                    statement.executeUpdate();
                    try (ResultSet keys = statement.getGeneratedKeys()) {
                        if (!keys.next()) {
                            throw new SQLException("Recensionens id kunde inte hämtas.");
                        }
                        reviewId = keys.getLong(1);
                    }
                }
                connection.commit();
                inserted = true;
                Map<String, Object> response = new LinkedHashMap<>();
                response.put("id", reviewId);
                response.put("status", "VISIBLE");
                response.put("message", "Tack för din recension!");
                return Response.status(Response.Status.CREATED).entity(response).build();
            } finally {
                releaseLock(connection, lockName);
            }
        } catch (IllegalArgumentException e) {
            return error(Response.Status.BAD_REQUEST, e.getMessage());
        } catch (SQLException | IOException e) {
            return error(Response.Status.INTERNAL_SERVER_ERROR, "Recensionen kunde inte sparas.");
        } finally {
            if (!inserted && storedFile != null) {
                imageStore.delete(storedFile);
            }
        }
    }

    @GET
    @Path("images/{filename}")
    @Produces({"image/jpeg", "image/png", MediaType.APPLICATION_JSON})
    public Response image(@PathParam("filename") String fileName) {
        java.nio.file.Path path = imageStore.resolve(fileName);
        if (path == null || !Files.isRegularFile(path)) {
            return error(Response.Status.NOT_FOUND, "Bilden hittades inte.");
        }
        try {
            InputStream stream = Files.newInputStream(path);
            return Response.ok(stream)
                    .type(imageStore.contentType(fileName))
                    .header("Cache-Control", "public, max-age=86400")
                    .build();
        } catch (IOException e) {
            return error(Response.Status.INTERNAL_SERVER_ERROR, "Bilden kunde inte läsas.");
        }
    }

    private Map<String, Object> performanceDto(ResultSet rs, UriInfo uriInfo) throws SQLException {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", rs.getLong("id"));
        result.put("bandName", rs.getString("band_name"));
        result.put("description", rs.getString("description"));
        result.put("startsAt", DATE_TIME_FORMAT.format(rs.getTimestamp("starts_at").toLocalDateTime()));
        result.put("imagePath", imageUrl(uriInfo, rs.getString("image_path")));
        java.math.BigDecimal average = rs.getBigDecimal("average_rating");
        result.put("averageRating", average == null ? null : average.setScale(1, RoundingMode.HALF_UP).doubleValue());
        result.put("reviewCount", rs.getLong("review_count"));
        return result;
    }

    private List<Map<String, Object>> readReviews(Connection connection, String condition,
                                                  SqlBinder binder, UriInfo uriInfo) throws SQLException {
        String sql = "SELECT r.id, r.review_type, r.performance_id, r.guest_name, r.rating, r." +
                COMMENT_COLUMN + " AS review_comment, r.image_path, r.status, r.created_at FROM reviews r WHERE " +
                condition + " AND r.status = 'VISIBLE' ORDER BY r.created_at DESC, r.id DESC";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            binder.bind(statement);
            try (ResultSet rs = statement.executeQuery()) {
                List<Map<String, Object>> reviews = new ArrayList<>();
                while (rs.next()) {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("id", rs.getLong("id"));
                    item.put("type", rs.getString("review_type"));
                    long performanceId = rs.getLong("performance_id");
                    item.put("performanceId", rs.wasNull() ? null : performanceId);
                    item.put("guestName", rs.getString("guest_name"));
                    item.put("rating", rs.getInt("rating"));
                    item.put("comment", rs.getString("review_comment"));
                    item.put("imagePath", imageUrl(uriInfo, rs.getString("image_path")));
                    item.put("status", rs.getString("status"));
                    item.put("createdAt", DATE_TIME_FORMAT.format(rs.getTimestamp("created_at").toLocalDateTime()));
                    reviews.add(item);
                }
                return reviews;
            }
        }
    }

    private boolean performanceExists(Connection connection, long performanceId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT 1 FROM performances WHERE id = ?")) {
            statement.setLong(1, performanceId);
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next();
            }
        }
    }

    private boolean keyMatches(Connection connection, String type, String key) throws SQLException {
        String expected = setting(connection, "FOOD".equals(type) ? "qr_key_food" : "qr_key_music");
        if (expected == null || key == null) {
            return false;
        }
        return MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
                key.getBytes(StandardCharsets.UTF_8));
    }

    private String setting(Connection connection, String key) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT setting_value FROM settings WHERE setting_key = ?")) {
            statement.setString(1, key);
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next() ? rs.getString(1) : null;
            }
        }
    }

    private Performance findCurrentPerformance(Connection connection, LocalDateTime now) throws SQLException {
        Performance upcoming = findFirstPerformance(connection, now, now.plusHours(1), true);
        if (upcoming != null) {
            return upcoming;
        }
        return findFirstPerformance(connection, now.minusHours(24), now, false);
    }

    private Performance findFirstPerformance(Connection connection, LocalDateTime from,
                                             LocalDateTime to, boolean ascending) throws SQLException {
        String order = ascending ? "ASC" : "DESC";
        String sql = "SELECT id, band_name, description, starts_at, image_path FROM performances " +
                "WHERE starts_at >= ? AND starts_at <= ? ORDER BY starts_at " + order + " LIMIT 1";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setTimestamp(1, Timestamp.valueOf(from));
            statement.setTimestamp(2, Timestamp.valueOf(to));
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next() ? performance(rs) : null;
            }
        }
    }

    private Performance findNextPerformance(Connection connection, LocalDateTime after) throws SQLException {
        String sql = "SELECT id, band_name, description, starts_at, image_path FROM performances " +
                "WHERE starts_at > ? ORDER BY starts_at ASC LIMIT 1";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setTimestamp(1, Timestamp.valueOf(after));
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next() ? performance(rs) : null;
            }
        }
    }

    private Performance performance(ResultSet rs) throws SQLException {
        return new Performance(rs.getLong("id"), rs.getString("band_name"), rs.getString("description"),
                rs.getTimestamp("starts_at").toLocalDateTime(), rs.getString("image_path"));
    }

    private int countReviewsToday(Connection connection, String ipHash) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT COUNT(*) FROM reviews WHERE ip_hash = ? " +
                        "AND created_at >= CURRENT_DATE AND created_at < DATE_ADD(CURRENT_DATE, INTERVAL 1 DAY)")) {
            statement.setString(1, ipHash);
            try (ResultSet rs = statement.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    private boolean acquireLock(Connection connection, String lockName) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("SELECT GET_LOCK(?, 3)")) {
            statement.setString(1, lockName);
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next() && rs.getInt(1) == 1;
            }
        }
    }

    private void releaseLock(Connection connection, String lockName) {
        try (PreparedStatement statement = connection.prepareStatement("SELECT RELEASE_LOCK(?)")) {
            statement.setString(1, lockName);
            statement.executeQuery().close();
        } catch (SQLException ignored) {
            // Closing the pooled connection remains the final cleanup path.
        }
    }

    private String hashIp(String ip, String salt) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest((ip + salt).getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(digest.length * 2);
            for (byte value : digest) {
                hex.append(String.format(Locale.ROOT, "%02x", value & 0xff));
            }
            return hex.toString();
        } catch (Exception e) {
            throw new IllegalStateException("IP-adressen kunde inte hashas.", e);
        }
    }

    private String normalizeType(String type) {
        if (type == null) {
            return null;
        }
        String normalized = type.trim().toUpperCase(Locale.ROOT);
        return normalized.equals("FOOD") || normalized.equals("MUSIC") ? normalized : null;
    }

    private String imageUrl(UriInfo uriInfo, String fileName) {
        if (fileName == null || fileName.isBlank()) {
            return null;
        }
        return uriInfo.getBaseUriBuilder().path("public").path("images").path(fileName).build().toString();
    }

    private Response error(Response.Status status, String message) {
        return Response.status(status).entity(Map.of("error", message)).build();
    }

    private Response error(int status, String message) {
        return Response.status(status).entity(Map.of("error", message)).build();
    }

    @FunctionalInterface
    private interface SqlBinder {
        void bind(PreparedStatement statement) throws SQLException;
    }

    private record Performance(long id, String bandName, String description,
                               LocalDateTime startsAt, String imagePath) {}
}
