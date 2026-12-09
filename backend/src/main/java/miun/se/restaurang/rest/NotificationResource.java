package miun.se.restaurang.rest;

import jakarta.annotation.Resource;
import jakarta.ws.rs.*;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;

import miun.se.restaurang.dto.MarkReadRequest;
import miun.se.restaurang.dto.NotificationDto;

@Path("")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class NotificationResource {

    @Resource(lookup = "jdbc/database")
    private DataSource ds;

    @GET
    @Path("me/notifications")
    public Response notifications(@Context ContainerRequestContext ctx) {
        String me = (String) ctx.getProperty("employeeId");
        String sql = "SELECT * FROM notifications WHERE employee_id = ? ORDER BY created_at DESC";
        try (Connection conn = ds.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, me);
            List<NotificationDto> list = new ArrayList<>();
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    NotificationDto dto = new NotificationDto();
                    dto.setId(rs.getString("id"));
                    dto.setType(rs.getString("type"));
                    dto.setTitle(rs.getString("title"));
                    dto.setBody(rs.getString("body"));
                    dto.setCreatedAt(rs.getTimestamp("created_at").toInstant().toString());
                    dto.setRead(rs.getBoolean("is_read"));
                    dto.setSwapId(rs.getString("swap_id"));
                    list.add(dto);
                }
            }
            return Response.ok(list).build();
        } catch (Exception e) {
            return Response.serverError().entity("{\"error\":\"" + e.getMessage() + "\"}").build();
        }
    }

    @POST
    @Path("me/notifications/read")
    public Response markRead(MarkReadRequest req, @Context ContainerRequestContext ctx) {
        String me = (String) ctx.getProperty("employeeId");
        if (req.getIds() == null || req.getIds().isEmpty()) {
            return Response.ok().build();
        }
        StringBuilder sb = new StringBuilder("UPDATE notifications SET is_read = TRUE WHERE employee_id = ? AND id IN (");
        for (int i = 0; i < req.getIds().size(); i++) {
            sb.append(i > 0 ? ",?" : "?");
        }
        sb.append(")");
        try (Connection conn = ds.getConnection();
             PreparedStatement ps = conn.prepareStatement(sb.toString())) {
            ps.setString(1, me);
            for (int i = 0; i < req.getIds().size(); i++) {
                ps.setString(2 + i, req.getIds().get(i));
            }
            ps.executeUpdate();
            return Response.ok().build();
        } catch (Exception e) {
            return Response.serverError().entity("{\"error\":\"" + e.getMessage() + "\"}").build();
        }
    }
}
