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

import miun.se.restaurang.dto.DeviceTokenRequest;

@Path("")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class DeviceTokenResource {

    @Resource(lookup = "jdbc/database")
    private DataSource ds;

    @POST
    @Path("me/device-token")
    public Response register(DeviceTokenRequest req, @Context ContainerRequestContext ctx) {
        String me = (String) ctx.getProperty("employeeId");
        String sql = "INSERT INTO device_tokens (employee_id, fcm_token) VALUES (?, ?) " +
                "ON DUPLICATE KEY UPDATE created_at = CURRENT_TIMESTAMP";
        try (Connection conn = ds.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, me);
            ps.setString(2, req.getFcmToken());
            ps.executeUpdate();
            return Response.ok().build();
        } catch (Exception e) {
            return Response.serverError().entity("{\"error\":\"" + e.getMessage() + "\"}").build();
        }
    }
}
