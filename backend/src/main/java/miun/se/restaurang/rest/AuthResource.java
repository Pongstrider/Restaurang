package miun.se.restaurang.rest;

import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import javax.sql.DataSource;
import jakarta.annotation.Resource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

import miun.se.restaurang.auth.PasswordUtil;
import miun.se.restaurang.auth.TokenStore;
import miun.se.restaurang.dto.EmployeeDto;
import miun.se.restaurang.dto.LoginRequest;
import miun.se.restaurang.dto.LoginResponse;

@Path("auth")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class AuthResource {

    @Resource(lookup = "jdbc/database")
    private DataSource ds;

    @Inject
    private TokenStore tokenStore;

    @POST
    @Path("login")
    public Response login(LoginRequest req) {
        String sql = "SELECT id, name, password_hash, role FROM employees WHERE email = ?";
        try (Connection conn = ds.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, req.getEmail().trim().toLowerCase());
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return Response.status(Response.Status.UNAUTHORIZED)
                            .entity("{\"error\":\"Fel e-post eller lösenord\"}").build();
                }
                String id = rs.getString("id");
                String name = rs.getString("name");
                String hash = rs.getString("password_hash");
                String role = rs.getString("role");

                if (!PasswordUtil.verify(req.getPassword(), hash)) {
                    return Response.status(Response.Status.UNAUTHORIZED)
                            .entity("{\"error\":\"Fel e-post eller lösenord\"}").build();
                }

                String token = tokenStore.createToken(id);
                return Response.ok(new LoginResponse(token, new EmployeeDto(id, name, role))).build();
            }
        } catch (Exception e) {
            return Response.serverError().entity("{\"error\":\"" + e.getMessage() + "\"}").build();
        }
    }
}
