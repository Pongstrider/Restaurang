package miun.se.restaurang.review;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.qrcode.QRCodeWriter;
import jakarta.annotation.Resource;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PATCH;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriInfo;

import javax.imageio.ImageIO;
import javax.sql.DataSource;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Path("admin")
@Produces(MediaType.APPLICATION_JSON)
public class AdminReviewResource {

    private static final int MAX_MULTIPART_BYTES = ReviewImageStore.MAX_UPLOAD_BYTES + 64 * 1024;
    private static final DateTimeFormatter DATE_TIME_FORMAT = DateTimeFormatter.ISO_LOCAL_DATE_TIME;
    private static final String COMMENT_COLUMN = String.valueOf((char) 96) + "comment" + (char) 96;

    @Resource(lookup = "jdbc/database")
    private DataSource dataSource;

    @Inject
    private ReviewImageStore imageStore;

    @GET
    @Path("performances")
    public Response performances(@Context UriInfo uriInfo) {
        String sql = "SELECT p.id, p.band_name, p.description, p.starts_at, p.image_path, " +
                "AVG(r.rating) AS average_rating, COUNT(r.id) AS review_count " +
                "FROM performances p LEFT JOIN reviews r ON r.performance_id = p.id " +
                "AND r.review_type = 'MUSIC' AND r.status = 'VISIBLE' " +
                "GROUP BY p.id ORDER BY p.starts_at ASC";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet rs = statement.executeQuery()) {
            List<Map<String, Object>> results = new ArrayList<>();
            while (rs.next()) {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("id", rs.getLong("id"));
                item.put("bandName", rs.getString("band_name"));
                item.put("description", rs.getString("description"));
                item.put("startsAt", DATE_TIME_FORMAT.format(rs.getTimestamp("starts_at").toLocalDateTime()));
                item.put("imagePath", imageUrl(uriInfo, rs.getString("image_path")));
                java.math.BigDecimal average = rs.getBigDecimal("average_rating");
                item.put("averageRating", average == null ? null : average.doubleValue());
                item.put("reviewCount", rs.getLong("review_count"));
                results.add(item);
            }
            return Response.ok(results).build();
        } catch (SQLException e) {
            return error(Response.Status.INTERNAL_SERVER_ERROR, "Uppträdandena kunde inte hämtas.");
        }
    }

    @POST
    @Path("performances")
    @Consumes(MediaType.MULTIPART_FORM_DATA)
    public Response createPerformance(InputStream body, @Context jakarta.ws.rs.core.HttpHeaders headers,
                                      @Context UriInfo uriInfo) {
        return savePerformance(null, body, headers, uriInfo);
    }

    @PUT
    @Path("performances/{id}")
    @Consumes(MediaType.MULTIPART_FORM_DATA)
    public Response updatePerformance(@PathParam("id") String id, InputStream body,
                                      @Context jakarta.ws.rs.core.HttpHeaders headers,
                                      @Context UriInfo uriInfo) {
        Long performanceId = parseId(id);
        if (performanceId == null) {
            return error(Response.Status.BAD_REQUEST, "Uppträdandets id är ogiltigt.");
        }
        return savePerformance(performanceId, body, headers, uriInfo);
    }

    @DELETE
    @Path("performances/{id}")
    public Response deletePerformance(@PathParam("id") String id) {
        Long performanceId = parseId(id);
        if (performanceId == null) {
            return error(Response.Status.BAD_REQUEST, "Uppträdandets id är ogiltigt.");
        }

        List<String> files = new ArrayList<>();
        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);
            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT image_path FROM performances WHERE id = ? FOR UPDATE")) {
                statement.setLong(1, performanceId);
                try (ResultSet rs = statement.executeQuery()) {
                    if (!rs.next()) {
                        connection.rollback();
                        return error(Response.Status.NOT_FOUND, "Uppträdandet hittades inte.");
                    }
                    addFile(files, rs.getString("image_path"));
                }
            }

            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT image_path FROM reviews WHERE performance_id = ?")) {
                statement.setLong(1, performanceId);
                try (ResultSet rs = statement.executeQuery()) {
                    while (rs.next()) {
                        addFile(files, rs.getString("image_path"));
                    }
                }
            }

            try (PreparedStatement statement = connection.prepareStatement(
                    "DELETE FROM performances WHERE id = ?")) {
                statement.setLong(1, performanceId);
                statement.executeUpdate();
            }
            connection.commit();
            files.forEach(imageStore::delete);
            return Response.noContent().build();
        } catch (SQLException e) {
            return error(Response.Status.INTERNAL_SERVER_ERROR, "Uppträdandet kunde inte tas bort.");
        }
    }

    @GET
    @Path("reviews")
    public Response reviews(@QueryParam("type") String type,
                            @QueryParam("performanceId") String performanceId,
                            @Context UriInfo uriInfo) {
        String normalizedType = normalizeType(type);
        if (type != null && !type.isBlank() && normalizedType == null) {
            return error(Response.Status.BAD_REQUEST, "type ska vara FOOD eller MUSIC.");
        }
        Long parsedPerformanceId = null;
        if (performanceId != null && !performanceId.isBlank()) {
            parsedPerformanceId = parseId(performanceId);
            if (parsedPerformanceId == null) {
                return error(Response.Status.BAD_REQUEST, "performanceId är ogiltigt.");
            }
        }

        StringBuilder sql = new StringBuilder(
                "SELECT r.id, r.review_type, r.performance_id, p.band_name, r.guest_name, r.rating, r." +
                        COMMENT_COLUMN + " AS review_comment, r.image_path, r.status, r.created_at " +
                        "FROM reviews r LEFT JOIN performances p ON p.id = r.performance_id WHERE 1 = 1");
        if (normalizedType != null) {
            sql.append(" AND r.review_type = ?");
        }
        if (parsedPerformanceId != null) {
            sql.append(" AND r.performance_id = ?");
        }
        sql.append(" ORDER BY r.created_at DESC, r.id DESC");

        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql.toString())) {
            int parameter = 1;
            if (normalizedType != null) {
                statement.setString(parameter++, normalizedType);
            }
            if (parsedPerformanceId != null) {
                statement.setLong(parameter, parsedPerformanceId);
            }
            try (ResultSet rs = statement.executeQuery()) {
                List<Map<String, Object>> results = new ArrayList<>();
                while (rs.next()) {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("id", rs.getLong("id"));
                    item.put("type", rs.getString("review_type"));
                    long linkedPerformanceId = rs.getLong("performance_id");
                    item.put("performanceId", rs.wasNull() ? null : linkedPerformanceId);
                    item.put("bandName", rs.getString("band_name"));
                    item.put("guestName", rs.getString("guest_name"));
                    item.put("rating", rs.getInt("rating"));
                    item.put("comment", rs.getString("review_comment"));
                    item.put("imagePath", imageUrl(uriInfo, rs.getString("image_path")));
                    item.put("status", rs.getString("status"));
                    item.put("createdAt", DATE_TIME_FORMAT.format(rs.getTimestamp("created_at").toLocalDateTime()));
                    results.add(item);
                }
                return Response.ok(results).build();
            }
        } catch (SQLException e) {
            return error(Response.Status.INTERNAL_SERVER_ERROR, "Recensionerna kunde inte hämtas.");
        }
    }

    @PATCH
    @Path("reviews/{id}")
    @Consumes(MediaType.APPLICATION_JSON)
    public Response updateReviewStatus(@PathParam("id") String id, Map<String, String> request) {
        Long reviewId = parseId(id);
        if (reviewId == null) {
            return error(Response.Status.BAD_REQUEST, "Recensionens id är ogiltigt.");
        }
        String status = request == null ? null : request.get("status");
        if (status == null) {
            return error(Response.Status.BAD_REQUEST, "Ange status VISIBLE eller HIDDEN.");
        }
        status = status.trim().toUpperCase(Locale.ROOT);
        if (!status.equals("VISIBLE") && !status.equals("HIDDEN")) {
            return error(Response.Status.BAD_REQUEST, "Ange status VISIBLE eller HIDDEN.");
        }

        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "UPDATE reviews SET status = ? WHERE id = ?")) {
            statement.setString(1, status);
            statement.setLong(2, reviewId);
            if (statement.executeUpdate() == 0) {
                return error(Response.Status.NOT_FOUND, "Recensionen hittades inte.");
            }
            return Response.noContent().build();
        } catch (SQLException e) {
            return error(Response.Status.INTERNAL_SERVER_ERROR, "Recensionen kunde inte uppdateras.");
        }
    }

    @DELETE
    @Path("reviews/{id}")
    public Response deleteReview(@PathParam("id") String id) {
        Long reviewId = parseId(id);
        if (reviewId == null) {
            return error(Response.Status.BAD_REQUEST, "Recensionens id är ogiltigt.");
        }

        String imageFile;
        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);
            try (PreparedStatement select = connection.prepareStatement(
                    "SELECT image_path FROM reviews WHERE id = ? FOR UPDATE")) {
                select.setLong(1, reviewId);
                try (ResultSet rs = select.executeQuery()) {
                    if (!rs.next()) {
                        connection.rollback();
                        return error(Response.Status.NOT_FOUND, "Recensionen hittades inte.");
                    }
                    imageFile = rs.getString("image_path");
                }
            }
            try (PreparedStatement delete = connection.prepareStatement("DELETE FROM reviews WHERE id = ?")) {
                delete.setLong(1, reviewId);
                delete.executeUpdate();
            }
            connection.commit();
            imageStore.delete(imageFile);
            return Response.noContent().build();
        } catch (SQLException e) {
            return error(Response.Status.INTERNAL_SERVER_ERROR, "Recensionen kunde inte tas bort.");
        }
    }

    @GET
    @Path("review-qr.png")
    @Produces({"image/png", MediaType.APPLICATION_JSON})
    public Response reviewQr(@QueryParam("type") String type) {
        String normalizedType = normalizeType(type);
        if (normalizedType == null) {
            return error(Response.Status.BAD_REQUEST, "Ange type=FOOD eller type=MUSIC.");
        }

        try (Connection connection = dataSource.getConnection()) {
            String key = setting(connection, settingKey(normalizedType));
            if (key == null || key.isBlank()) {
                return error(Response.Status.SERVICE_UNAVAILABLE, "QR-nyckeln saknas.");
            }

            String publicUrl = System.getProperty("restaurang.publicUrl", "http://localhost:8080/restaurang");
            publicUrl = publicUrl == null ? "" : publicUrl.trim().replaceAll("/+$", "");
            if (publicUrl.isBlank()) {
                return error(Response.Status.INTERNAL_SERVER_ERROR, "restaurang.publicUrl är tom.");
            }
            String targetUrl = publicUrl + "/recension.xhtml?type=" + normalizedType + "&k=" + key;

            Map<EncodeHintType, Object> hints = new LinkedHashMap<>();
            hints.put(EncodeHintType.CHARACTER_SET, StandardCharsets.UTF_8.name());
            hints.put(EncodeHintType.MARGIN, 2);
            var matrix = new QRCodeWriter().encode(targetUrl, BarcodeFormat.QR_CODE, 800, 800, hints);
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            if (!ImageIO.write(MatrixToImageWriter.toBufferedImage(matrix), "png", output)) {
                return error(Response.Status.INTERNAL_SERVER_ERROR, "QR-bilden kunde inte skapas.");
            }
            return Response.ok(output.toByteArray()).type("image/png")
                    .header("Cache-Control", "no-store")
                    .header("X-Review-Url", targetUrl)
                    .build();
        } catch (WriterException e) {
            return error(Response.Status.INTERNAL_SERVER_ERROR, "QR-länken kunde inte kodas.");
        } catch (SQLException | IOException e) {
            return error(Response.Status.INTERNAL_SERVER_ERROR, "QR-koden kunde inte hämtas.");
        }
    }

    @POST
    @Path("review-qr/rotate")
    public Response rotateReviewQr(@QueryParam("type") String type) {
        String normalizedType = normalizeType(type);
        if (normalizedType == null) {
            return error(Response.Status.BAD_REQUEST, "Ange type=FOOD eller type=MUSIC.");
        }

        String key = randomToken();
        try (Connection connection = dataSource.getConnection();
             PreparedStatement update = connection.prepareStatement(
                     "UPDATE settings SET setting_value = ? WHERE setting_key = ?")) {
            update.setString(1, key);
            update.setString(2, settingKey(normalizedType));
            if (update.executeUpdate() == 0) {
                try (PreparedStatement insert = connection.prepareStatement(
                        "INSERT INTO settings (setting_key, setting_value) VALUES (?, ?)")) {
                    insert.setString(1, settingKey(normalizedType));
                    insert.setString(2, key);
                    insert.executeUpdate();
                }
            }
            Map<String, String> result = new LinkedHashMap<>();
            result.put("type", normalizedType);
            result.put("key", key);
            return Response.ok(result).build();
        } catch (SQLException e) {
            return error(Response.Status.INTERNAL_SERVER_ERROR, "QR-nyckeln kunde inte bytas.");
        }
    }

    private Response savePerformance(Long id, InputStream body,
                                     jakarta.ws.rs.core.HttpHeaders headers, UriInfo uriInfo) {
        MultipartFormData form;
        try {
            form = MultipartFormData.parse(body, headers.getHeaderString("Content-Type"), MAX_MULTIPART_BYTES);
        } catch (MultipartFormData.PayloadTooLargeException e) {
            return error(413, "Bilden får vara högst 5 MB.");
        } catch (IllegalArgumentException | IOException e) {
            return error(Response.Status.BAD_REQUEST,
                    e.getMessage() == null ? "Formuläret kunde inte läsas." : e.getMessage());
        }

        String bandName = form.field("name");
        String date = form.field("date");
        String time = form.field("time");
        if (bandName == null || bandName.isBlank() || bandName.strip().length() > 150
                || date == null || time == null) {
            return error(Response.Status.BAD_REQUEST, "Ange bandets namn, datum och tid.");
        }

        LocalDateTime startsAt;
        try {
            startsAt = LocalDateTime.of(LocalDate.parse(date), LocalTime.parse(time));
        } catch (DateTimeParseException e) {
            return error(Response.Status.BAD_REQUEST, "Datum och tid är ogiltiga.");
        }
        String description = form.field("description");
        if (description != null) {
            description = description.strip();
            if (description.isEmpty()) {
                description = null;
            } else if (description.codePointCount(0, description.length()) > 2000) {
                return error(Response.Status.BAD_REQUEST, "Beskrivningen får vara högst 2000 tecken.");
            }
        }

        MultipartFormData.Part image = form.file("image");
        if (image != null && !image.fileName().isBlank()
                && image.content().length > ReviewImageStore.MAX_UPLOAD_BYTES) {
            return error(413, "Bilden får vara högst 5 MB.");
        }

        boolean creating = id == null;
        String newImageFile = null;
        String oldImageFile = null;
        boolean committed = false;
        Map<String, Object> response = new LinkedHashMap<>();
        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);
            if (id != null) {
                try (PreparedStatement select = connection.prepareStatement(
                        "SELECT image_path FROM performances WHERE id = ? FOR UPDATE")) {
                    select.setLong(1, id);
                    try (ResultSet rs = select.executeQuery()) {
                        if (!rs.next()) {
                            connection.rollback();
                            return error(Response.Status.NOT_FOUND, "Uppträdandet hittades inte.");
                        }
                        oldImageFile = rs.getString("image_path");
                    }
                }
            }

            String imageFile = oldImageFile;
            if (image != null && !image.fileName().isBlank() && image.content().length > 0) {
                ReviewImageStore.StoredImage saved = imageStore.store(image.content());
                newImageFile = saved.fileName();
                imageFile = newImageFile;
            }

            if (id == null) {
                String insert = "INSERT INTO performances (band_name, description, starts_at, image_path) " +
                        "VALUES (?, ?, ?, ?)";
                try (PreparedStatement statement = connection.prepareStatement(
                        insert, PreparedStatement.RETURN_GENERATED_KEYS)) {
                    statement.setString(1, bandName.strip());
                    statement.setString(2, description);
                    statement.setTimestamp(3, Timestamp.valueOf(startsAt));
                    statement.setString(4, imageFile);
                    statement.executeUpdate();
                    try (ResultSet keys = statement.getGeneratedKeys()) {
                        if (!keys.next()) {
                            throw new SQLException("Uppträdandets id kunde inte hämtas.");
                        }
                        id = keys.getLong(1);
                    }
                }
            } else {
                String update = "UPDATE performances SET band_name = ?, description = ?, starts_at = ?, image_path = ? " +
                        "WHERE id = ?";
                try (PreparedStatement statement = connection.prepareStatement(update)) {
                    statement.setString(1, bandName.strip());
                    statement.setString(2, description);
                    statement.setTimestamp(3, Timestamp.valueOf(startsAt));
                    statement.setString(4, imageFile);
                    statement.setLong(5, id);
                    statement.executeUpdate();
                }
            }

            connection.commit();
            committed = true;
            if (newImageFile != null && oldImageFile != null) {
                imageStore.delete(oldImageFile);
            }

            response.put("id", id);
            response.put("bandName", bandName.strip());
            response.put("description", description);
            response.put("startsAt", DATE_TIME_FORMAT.format(startsAt));
            response.put("imagePath", imageUrl(uriInfo, imageFile));
            return Response.status(creating ? Response.Status.CREATED : Response.Status.OK)
                    .entity(response).build();
        } catch (IllegalArgumentException e) {
            return error(Response.Status.BAD_REQUEST, e.getMessage());
        } catch (SQLException | IOException e) {
            return error(Response.Status.INTERNAL_SERVER_ERROR, "Uppträdandet kunde inte sparas.");
        } finally {
            if (!committed && newImageFile != null) {
                imageStore.delete(newImageFile);
            }
        }
    }

    private Long parseId(String id) {
        try {
            long parsed = Long.parseLong(id);
            return parsed > 0 ? parsed : null;
        } catch (Exception e) {
            return null;
        }
    }

    private String normalizeType(String type) {
        if (type == null) {
            return null;
        }
        String normalized = type.trim().toUpperCase(Locale.ROOT);
        return normalized.equals("FOOD") || normalized.equals("MUSIC") ? normalized : null;
    }

    private String settingKey(String type) {
        return "FOOD".equals(type) ? "qr_key_food" : "qr_key_music";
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

    private String randomToken() {
        byte[] bytes = new byte[24];
        new SecureRandom().nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String imageUrl(UriInfo uriInfo, String fileName) {
        if (fileName == null || fileName.isBlank()) {
            return null;
        }
        return uriInfo.getBaseUriBuilder().path("public").path("images").path(fileName).build().toString();
    }

    private void addFile(List<String> files, String file) {
        if (file != null && !file.isBlank()) {
            files.add(file);
        }
    }

    private Response error(Response.Status status, String message) {
        return Response.status(status).entity(Map.of("error", message)).build();
    }

    private Response error(int status, String message) {
        return Response.status(status).entity(Map.of("error", message)).build();
    }
}
