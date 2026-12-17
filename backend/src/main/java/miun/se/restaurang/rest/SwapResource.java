package miun.se.restaurang.rest;

import jakarta.annotation.Resource;
import jakarta.ws.rs.*;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import javax.sql.DataSource;
import java.sql.*;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import miun.se.restaurang.dto.EmployeeDto;
import miun.se.restaurang.dto.ShiftDto;
import miun.se.restaurang.dto.SwapRequestDto;

@Path("swaps")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class SwapResource {

    @Resource(lookup = "jdbc/database")
    private DataSource ds;

    @GET
    @Path("incoming")
    public Response incoming(@Context ContainerRequestContext ctx) {
        String me = (String) ctx.getProperty("employeeId");
        String sql = "SELECT sr.id, sr.shift_id, sr.from_employee_id, sr.created_at, " +
                "e.id AS emp_id, e.name AS emp_name " +
                "FROM swap_requests sr JOIN employees e ON sr.from_employee_id = e.id " +
                "WHERE sr.to_employee_id = ? AND sr.status = 'PENDING' ORDER BY sr.created_at DESC";
        try (Connection conn = ds.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, me);
            List<SwapRequestDto> list = new ArrayList<>();
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    SwapRequestDto dto = new SwapRequestDto();
                    dto.setId(rs.getString("id"));
                    dto.setFrom(new EmployeeDto(rs.getString("emp_id"), rs.getString("emp_name")));
                    dto.setCreatedAt(rs.getTimestamp("created_at").toInstant().toString());
                    dto.setShift(findShiftDto(conn, rs.getString("shift_id")));
                    list.add(dto);
                }
            }
            return Response.ok(list).build();
        } catch (Exception e) {
            return Response.serverError().entity("{\"error\":\"" + e.getMessage() + "\"}").build();
        }
    }

    @POST
    @Path("{id}/accept")
    public Response accept(@PathParam("id") String swapId, @Context ContainerRequestContext ctx) {
        String me = (String) ctx.getProperty("employeeId");
        try (Connection conn = ds.getConnection()) {
            conn.setAutoCommit(false);

            String shiftId = null;
            String prevOwner = null;
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT shift_id, from_employee_id FROM swap_requests WHERE id = ? AND to_employee_id = ? AND status = 'PENDING'")) {
                ps.setString(1, swapId);
                ps.setString(2, me);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        return Response.status(Response.Status.CONFLICT)
                                .entity("{\"error\":\"Förfrågan gäller inte längre\"}").build();
                    }
                    shiftId = rs.getString("shift_id");
                    prevOwner = rs.getString("from_employee_id");
                }
            }

            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE shifts SET employee_id=?, status='SWAPPED', release_reason=NULL, released_by=NULL, released_at=NULL, released_to=NULL, released_to_employee_id=NULL WHERE id=?")) {
                ps.setString(1, me);
                ps.setString(2, shiftId);
                ps.executeUpdate();
            }

            try (PreparedStatement ps = conn.prepareStatement("UPDATE swap_requests SET status='ACCEPTED' WHERE id=?")) {
                ps.setString(1, swapId);
                ps.executeUpdate();
            }

            String myName = getEmployeeName(conn, me);
            insertNotification(conn, prevOwner, "SWAP_ACCEPTED", myName + " tog ditt pass", "Passet har bytt ägare.", null);
            ShiftDto changedShift = findShiftDto(conn, shiftId);
            AdminEventNotifications.insert(conn, "ADMIN_SWAP_ACCEPTED", "Passbyte genomfört",
                    myName + " tog passet från " + getEmployeeName(conn, prevOwner) + " den " +
                            changedShift.getDate() + " " + changedShift.getStart() + "–" +
                            changedShift.getEnd() + ".", swapId);

            conn.commit();
            ShiftDto result = findShiftDto(conn, shiftId);
            return Response.ok(result).build();
        } catch (Exception e) {
            return Response.serverError().entity("{\"error\":\"" + e.getMessage() + "\"}").build();
        }
    }

    @POST
    @Path("{id}/decline")
    public Response decline(@PathParam("id") String swapId, @Context ContainerRequestContext ctx) {
        String me = (String) ctx.getProperty("employeeId");
        try (Connection conn = ds.getConnection()) {
            conn.setAutoCommit(false);

            String shiftId = null;
            String prevOwner = null;
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT shift_id, from_employee_id FROM swap_requests WHERE id = ? AND to_employee_id = ? AND status = 'PENDING'")) {
                ps.setString(1, swapId);
                ps.setString(2, me);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        return Response.status(Response.Status.CONFLICT)
                                .entity("{\"error\":\"Förfrågan gäller inte längre\"}").build();
                    }
                    shiftId = rs.getString("shift_id");
                    prevOwner = rs.getString("from_employee_id");
                }
            }

            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE shifts SET status='ASSIGNED', release_reason=NULL, released_by=NULL, released_at=NULL, released_to=NULL, released_to_employee_id=NULL WHERE id=?")) {
                ps.setString(1, shiftId);
                ps.executeUpdate();
            }

            try (PreparedStatement ps = conn.prepareStatement("UPDATE swap_requests SET status='DECLINED' WHERE id=?")) {
                ps.setString(1, swapId);
                ps.executeUpdate();
            }

            String myName = getEmployeeName(conn, me);
            insertNotification(conn, prevOwner, "SWAP_DECLINED", myName + " kunde inte ta passet", "Passet är fortfarande ditt.", null);
            ShiftDto declinedShift = findShiftDto(conn, shiftId);
            AdminEventNotifications.insert(conn, "ADMIN_SWAP_DECLINED", "Passbyte avböjt",
                    myName + " tackade nej till passet från " + getEmployeeName(conn, prevOwner) +
                            " den " + declinedShift.getDate() + ".", swapId);

            conn.commit();
            return Response.ok().build();
        } catch (Exception e) {
            return Response.serverError().entity("{\"error\":\"" + e.getMessage() + "\"}").build();
        }
    }

    // ---- Helpers ----

    private ShiftDto findShiftDto(Connection conn, String id) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("SELECT * FROM shifts WHERE id = ?")) {
            ps.setString(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;
                ShiftDto dto = new ShiftDto();
                dto.setId(rs.getString("id"));
                dto.setDate(rs.getDate("shift_date").toLocalDate().toString());
                dto.setType(rs.getString("type"));
                dto.setStart(rs.getTime("start_time").toLocalTime().toString());
                dto.setEnd(rs.getTime("end_time").toLocalTime().toString());
                dto.setEmployeeId(rs.getString("employee_id"));
                dto.setStatus(rs.getString("status"));
                dto.setReleaseReason(rs.getString("release_reason"));
                String relById = rs.getString("released_by");
                if (relById != null) {
                    dto.setReleasedBy(findEmployee(conn, relById));
                }
                Timestamp relAt = rs.getTimestamp("released_at");
                if (relAt != null) dto.setReleasedAt(relAt.toInstant().toString());
                dto.setReleasedTo(rs.getString("released_to"));
                dto.setReleasedToEmployeeId(rs.getString("released_to_employee_id"));

                List<EmployeeDto> coworkers = new ArrayList<>();
                try (PreparedStatement ps2 = conn.prepareStatement(
                        "SELECT e.id, e.name FROM shifts s JOIN employees e ON s.employee_id = e.id " +
                                "WHERE s.shift_date = ? AND s.type = ? AND s.employee_id != ? " +
                                "AND e.active = TRUE AND e.role <> 'ADMIN'")) {
                    ps2.setDate(1, rs.getDate("shift_date"));
                    ps2.setString(2, dto.getType());
                    ps2.setString(3, dto.getEmployeeId());
                    try (ResultSet rs2 = ps2.executeQuery()) {
                        while (rs2.next()) {
                            coworkers.add(new EmployeeDto(rs2.getString("id"), rs2.getString("name")));
                        }
                    }
                }
                dto.setCoworkers(coworkers);
                return dto;
            }
        }
    }

    private EmployeeDto findEmployee(Connection conn, String id) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("SELECT id, name FROM employees WHERE id = ?")) {
            ps.setString(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? new EmployeeDto(rs.getString("id"), rs.getString("name")) : null;
            }
        }
    }

    private String getEmployeeName(Connection conn, String id) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("SELECT name FROM employees WHERE id = ?")) {
            ps.setString(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getString("name") : "?";
            }
        }
    }

    private void insertNotification(Connection conn, String recipientId, String type, String title, String body, String swapId) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO notifications (id, employee_id, type, title, body, swap_id) VALUES (?,?,?,?,?,?)")) {
            ps.setString(1, "n-" + UUID.randomUUID());
            ps.setString(2, recipientId);
            ps.setString(3, type);
            ps.setString(4, title);
            ps.setString(5, body);
            ps.setString(6, swapId);
            ps.executeUpdate();
        }
    }
}
