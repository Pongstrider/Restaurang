package miun.se.restaurang.rest;

import jakarta.annotation.Resource;
import jakarta.ws.rs.*;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import javax.sql.DataSource;
import java.sql.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import miun.se.restaurang.dto.AdminShiftRequest;
import miun.se.restaurang.dto.NotificationDto;
import miun.se.restaurang.dto.EmployeeDto;
import miun.se.restaurang.dto.ShiftDto;

@Path("admin")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class AdminShiftResource {

    @Resource(lookup = "jdbc/database")
    private DataSource ds;

    @GET
    @Path("employees")
    public Response allEmployees(@Context ContainerRequestContext ctx) {
        Response denied = requireAdmin(ctx);
        if (denied != null) return denied;

        try (Connection conn = ds.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "SELECT id, name, email, role FROM employees " +
                             "WHERE active = TRUE AND role <> 'ADMIN' ORDER BY name")) {
            List<EmployeeDto> list = new ArrayList<>();
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new EmployeeDto(rs.getString("id"), rs.getString("name"),
                            rs.getString("role"), rs.getString("email")));
                }
            }
            return Response.ok(list).build();
        } catch (Exception e) {
            return Response.serverError().entity("{\"error\":\"" + e.getMessage() + "\"}").build();
        }
    }

    @GET
    @Path("shifts")
    public Response shiftsByRange(@QueryParam("from") String from,
                                  @QueryParam("to") String to,
                                  @Context ContainerRequestContext ctx) {
        Response denied = requireAdmin(ctx);
        if (denied != null) return denied;

        if (from == null || to == null) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity("{\"error\":\"Ange from och to (YYYY-MM-DD)\"}").build();
        }

        String sql = "SELECT s.*, e.name AS employee_name FROM shifts s " +
                "JOIN employees e ON s.employee_id = e.id " +
                "WHERE s.shift_date BETWEEN ? AND ? ORDER BY s.shift_date, s.start_time";
        try (Connection conn = ds.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setDate(1, Date.valueOf(LocalDate.parse(from)));
            ps.setDate(2, Date.valueOf(LocalDate.parse(to)));
            List<ShiftDto> list = new ArrayList<>();
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    ShiftDto dto = new ShiftDto();
                    dto.setId(rs.getString("id"));
                    dto.setDate(rs.getDate("shift_date").toLocalDate().toString());
                    dto.setType(rs.getString("type"));
                    dto.setStart(rs.getTime("start_time").toLocalTime().toString());
                    dto.setEnd(rs.getTime("end_time").toLocalTime().toString());
                    dto.setEmployeeId(rs.getString("employee_id"));
                    dto.setStatus(rs.getString("status"));
                    dto.setEmployeeName(rs.getString("employee_name"));
                    list.add(dto);
                }
            }
            return Response.ok(list).build();
        } catch (Exception e) {
            return Response.serverError().entity("{\"error\":\"" + e.getMessage() + "\"}").build();
        }
    }

    @POST
    @Path("shifts")
    public Response createShift(AdminShiftRequest req, @Context ContainerRequestContext ctx) {
        Response denied = requireAdmin(ctx);
        if (denied != null) return denied;

        if (req == null || req.getEmployeeId() == null || req.getDate() == null ||
                req.getType() == null || req.getStart() == null || req.getEnd() == null) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity("{\"error\":\"Alla fält krävs: employeeId, date, type, start, end\"}").build();
        }

        String id = UUID.randomUUID().toString();
        String sql = "INSERT INTO shifts (id, employee_id, shift_date, type, start_time, end_time, status) " +
                "VALUES (?, ?, ?, ?, ?, ?, 'ASSIGNED')";
        try (Connection conn = ds.getConnection();
             PreparedStatement employee = conn.prepareStatement(
                     "SELECT 1 FROM employees WHERE id = ? AND active = TRUE AND role <> 'ADMIN'")) {
            employee.setString(1, req.getEmployeeId());
            try (ResultSet rs = employee.executeQuery()) {
                if (!rs.next()) {
                    return Response.status(Response.Status.BAD_REQUEST)
                            .entity("{\"error\":\"Personalen saknas eller kontot är inaktivt\"}").build();
                }
            }

            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, id);
                ps.setString(2, req.getEmployeeId());
                ps.setDate(3, Date.valueOf(LocalDate.parse(req.getDate())));
                ps.setString(4, req.getType());
                ps.setTime(5, Time.valueOf(req.getStart() + ":00"));
                ps.setTime(6, Time.valueOf(req.getEnd() + ":00"));
                ps.executeUpdate();
            }
            return Response.status(Response.Status.CREATED)
                    .entity("{\"id\":\"" + id + "\"}").build();
        } catch (Exception e) {
            return Response.serverError().entity("{\"error\":\"Passet kunde inte skapas\"}").build();
        }
    }

    @PUT
    @Path("shifts/{id}")
    public Response updateShift(@PathParam("id") String id, AdminShiftRequest req,
                                @Context ContainerRequestContext ctx) {
        Response denied = requireAdmin(ctx);
        if (denied != null) return denied;

        StringBuilder sql = new StringBuilder("UPDATE shifts SET ");
        List<Object> params = new ArrayList<>();
        boolean first = true;

        if (req.getEmployeeId() != null) {
            sql.append("employee_id = ?");
            params.add(req.getEmployeeId());
            first = false;
        }
        if (req.getDate() != null) {
            if (!first) sql.append(", ");
            sql.append("shift_date = ?");
            params.add(Date.valueOf(LocalDate.parse(req.getDate())));
            first = false;
        }
        if (req.getType() != null) {
            if (!first) sql.append(", ");
            sql.append("type = ?");
            params.add(req.getType());
            first = false;
        }
        if (req.getStart() != null) {
            if (!first) sql.append(", ");
            sql.append("start_time = ?");
            params.add(Time.valueOf(req.getStart() + ":00"));
            first = false;
        }
        if (req.getEnd() != null) {
            if (!first) sql.append(", ");
            sql.append("end_time = ?");
            params.add(Time.valueOf(req.getEnd() + ":00"));
            first = false;
        }

        if (params.isEmpty()) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity("{\"error\":\"Inget att uppdatera\"}").build();
        }

        sql.append(" WHERE id = ?");
        params.add(id);

        try (Connection conn = ds.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }
            int rows = ps.executeUpdate();
            if (rows == 0) {
                return Response.status(Response.Status.NOT_FOUND)
                        .entity("{\"error\":\"Passet finns inte\"}").build();
            }
            return Response.ok("{\"updated\":true}").build();
        } catch (Exception e) {
            return Response.serverError().entity("{\"error\":\"" + e.getMessage() + "\"}").build();
        }
    }

    @DELETE
    @Path("shifts/{id}")
    public Response deleteShift(@PathParam("id") String id, @Context ContainerRequestContext ctx) {
        Response denied = requireAdmin(ctx);
        if (denied != null) return denied;

        try (Connection conn = ds.getConnection()) {
            conn.setAutoCommit(false);
            try (PreparedStatement ps = conn.prepareStatement("DELETE FROM swap_requests WHERE shift_id = ?")) {
                ps.setString(1, id);
                ps.executeUpdate();
            }
            try (PreparedStatement ps = conn.prepareStatement("DELETE FROM shifts WHERE id = ?")) {
                ps.setString(1, id);
                int rows = ps.executeUpdate();
                if (rows == 0) {
                    conn.rollback();
                    return Response.status(Response.Status.NOT_FOUND)
                            .entity("{\"error\":\"Passet finns inte\"}").build();
                }
            }
            conn.commit();
            return Response.ok("{\"deleted\":true}").build();
        } catch (Exception e) {
            return Response.serverError().entity("{\"error\":\"" + e.getMessage() + "\"}").build();
        }
    }

    @GET
    @Path("notifications")
    public Response adminNotifications(@Context ContainerRequestContext ctx) {
        Response denied = requireAdmin(ctx);
        if (denied != null) return denied;

        String employeeId = (String) ctx.getProperty("employeeId");
        String sql = "SELECT * FROM notifications WHERE employee_id = ? AND type LIKE 'ADMIN%' ORDER BY created_at DESC";
        try (Connection conn = ds.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, employeeId);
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

    private Response requireAdmin(ContainerRequestContext ctx) {
        String employeeId = (String) ctx.getProperty("employeeId");
        if (employeeId == null) {
            return Response.status(Response.Status.UNAUTHORIZED)
                    .entity("{\"error\":\"Ej inloggad\"}").build();
        }
        try (Connection conn = ds.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "SELECT role, active FROM employees WHERE id = ?")) {
            ps.setString(1, employeeId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return Response.status(Response.Status.FORBIDDEN)
                            .entity("{\"error\":\"Bara restaurangansvariga har åtkomst\"}").build();
                }
                String role = rs.getString("role");
                if (!rs.getBoolean("active") || !("ADMIN".equals(role) || "MANAGER".equals(role))) {
                    return Response.status(Response.Status.FORBIDDEN)
                            .entity("{\"error\":\"Bara restaurangansvariga har åtkomst\"}").build();
                }
            }
        } catch (Exception e) {
            return Response.serverError().entity("{\"error\":\"" + e.getMessage() + "\"}").build();
        }
        return null;
    }
}
