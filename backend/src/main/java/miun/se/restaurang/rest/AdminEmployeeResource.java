package miun.se.restaurang.rest;

import jakarta.annotation.Resource;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.container.ContainerRequestContext;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import miun.se.restaurang.auth.PasswordUtil;
import miun.se.restaurang.auth.TokenStore;
import miun.se.restaurang.dto.AdminEmployeeRequest;
import miun.se.restaurang.dto.EmployeeDto;

@Path("admin/employees")
@Consumes(MediaType.APPLICATION_JSON)
@jakarta.ws.rs.Produces(MediaType.APPLICATION_JSON)
public class AdminEmployeeResource {
    @Resource(lookup = "jdbc/database")
    private DataSource ds;

    @Inject
    private TokenStore tokenStore;

    @GET
    public Response list(@Context ContainerRequestContext ctx) {
        Response denied = requireAdmin(ctx);
        if (denied != null) return denied;

        String sql = "SELECT id, name, role, email FROM employees " +
                "WHERE active = TRUE AND UPPER(role) <> 'ADMIN' ORDER BY name";
        List<EmployeeDto> employees = new ArrayList<>();
        try (Connection conn = ds.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                employees.add(new EmployeeDto(
                        rs.getString("id"),
                        rs.getString("name"),
                        rs.getString("role"),
                        rs.getString("email")));
            }
            return Response.ok(employees).build();
        } catch (SQLException e) {
            return error(Response.Status.INTERNAL_SERVER_ERROR, "Personalen kunde inte hämtas.");
        }
    }

    @POST
    public Response create(AdminEmployeeRequest request, @Context ContainerRequestContext ctx) {
        Response denied = requireAdmin(ctx);
        if (denied != null) return denied;

        if (request == null) return error(Response.Status.BAD_REQUEST, "Fyll i namn, e-post och lösenord.");

        String name = request.getName() == null ? "" : request.getName().trim();
        String email = request.getEmail() == null
                ? ""
                : request.getEmail().trim().toLowerCase(Locale.ROOT);
        String password = request.getPassword() == null ? "" : request.getPassword();

        if (name.isBlank() || name.length() > 100) {
            return error(Response.Status.BAD_REQUEST, "Ange ett namn på högst 100 tecken.");
        }
        if (email.length() > 150 || !email.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
            return error(Response.Status.BAD_REQUEST, "Ange en giltig e-postadress.");
        }
        if (password.length() < 8 || password.length() > 128) {
            return error(Response.Status.BAD_REQUEST, "Lösenordet ska vara 8–128 tecken.");
        }

        String id = "e-" + UUID.randomUUID();
        String sql = "INSERT INTO employees (id, name, email, password_hash, role, active) " +
                "VALUES (?, ?, ?, ?, 'SERVITOR', TRUE)";
        try (Connection conn = ds.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, id);
            ps.setString(2, name);
            ps.setString(3, email);
            ps.setString(4, PasswordUtil.hash(password));
            ps.executeUpdate();
            return Response.status(Response.Status.CREATED)
                    .entity(new EmployeeDto(id, name, "SERVITOR", email))
                    .build();
        } catch (SQLException e) {
            String state = e.getSQLState();
            if (state != null && state.startsWith("23")) {
                return error(Response.Status.CONFLICT, "E-postadressen används redan.");
            }
            return error(Response.Status.INTERNAL_SERVER_ERROR, "Personalkontot kunde inte skapas.");
        }
    }

    @DELETE
    @Path("{id}")
    public Response remove(@PathParam("id") String id, @Context ContainerRequestContext ctx) {
        Response denied = requireAdmin(ctx);
        if (denied != null) return denied;
        if (id == null || id.isBlank()) return error(Response.Status.BAD_REQUEST, "Person saknas.");
        String actingEmployeeId = (String) ctx.getProperty("employeeId");

        try (Connection conn = ds.getConnection()) {
            conn.setAutoCommit(false);
            String role;
            boolean active;
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT role, active FROM employees WHERE id = ? FOR UPDATE")) {
                ps.setString(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        conn.rollback();
                        return error(Response.Status.NOT_FOUND, "Personen hittades inte.");
                    }
                    role = rs.getString("role");
                    active = rs.getBoolean("active");
                }
            }

            if (!active) {
                conn.rollback();
                return error(Response.Status.NOT_FOUND, "Personen är redan borttagen.");
            }
            if ("ADMIN".equals(role) || id.equals(actingEmployeeId)) {
                conn.rollback();
                return error(Response.Status.FORBIDDEN,
                        "Administratörskonton och det inloggade kontot kan inte tas bort här.");
            }

            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT COUNT(*) FROM shifts WHERE employee_id = ? AND shift_date >= CURDATE()")) {
                ps.setString(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    if (rs.getInt(1) > 0) {
                        conn.rollback();
                        return error(Response.Status.CONFLICT,
                                "Flytta eller ta bort personens framtida pass innan kontot tas bort.");
                    }
                }
            }

            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE employees SET active = FALSE WHERE id = ? AND active = TRUE")) {
                ps.setString(1, id);
                if (ps.executeUpdate() == 0) {
                    conn.rollback();
                    return error(Response.Status.NOT_FOUND, "Personen hittades inte.");
                }
            }
            conn.commit();
            tokenStore.removeTokensForEmployee(id);
            return Response.noContent().build();
        } catch (SQLException e) {
            return error(Response.Status.INTERNAL_SERVER_ERROR, "Personalkontot kunde inte tas bort.");
        }
    }

    private Response requireAdmin(ContainerRequestContext ctx) {
        String employeeId = (String) ctx.getProperty("employeeId");
        if (employeeId == null) return error(Response.Status.UNAUTHORIZED, "Ej inloggad.");

        try (Connection conn = ds.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "SELECT role, active FROM employees WHERE id = ?")) {
            ps.setString(1, employeeId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return error(Response.Status.FORBIDDEN, "Bara restaurangansvariga har åtkomst.");
                }
                String role = rs.getString("role");
                if (!rs.getBoolean("active") || !("ADMIN".equals(role) || "MANAGER".equals(role))) {
                    return error(Response.Status.FORBIDDEN, "Bara restaurangansvariga har åtkomst.");
                }
            }
        } catch (SQLException e) {
            return error(Response.Status.INTERNAL_SERVER_ERROR, "Behörigheten kunde inte kontrolleras.");
        }
        return null;
    }

    private Response error(Response.Status status, String message) {
        return Response.status(status).entity(Map.of("error", message)).build();
    }
}
