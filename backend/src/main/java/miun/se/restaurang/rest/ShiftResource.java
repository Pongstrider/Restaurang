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
import miun.se.restaurang.dto.ReleaseRequest;
import miun.se.restaurang.dto.ShiftDto;

@Path("")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class ShiftResource {

    @Resource(lookup = "jdbc/database")
    private DataSource ds;

    @GET
    @Path("me/shifts")
    public Response myShifts(@Context ContainerRequestContext ctx) {
        String me = (String) ctx.getProperty("employeeId");
        String sql = "SELECT * FROM shifts WHERE employee_id = ? AND shift_date >= CURDATE() ORDER BY shift_date, start_time";
        try (Connection conn = ds.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, me);
            List<ShiftDto> shifts = new ArrayList<>();
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    ShiftDto dto = mapShift(rs, conn);
                    dto.setCoworkers(findCoworkers(conn, dto.getDate(), dto.getType(), dto.getEmployeeId()));
                    shifts.add(dto);
                }
            }
            return Response.ok(shifts).build();
        } catch (Exception e) {
            return Response.serverError().entity("{\"error\":\"" + e.getMessage() + "\"}").build();
        }
    }

    @GET
    @Path("shifts/{id}")
    public Response shift(@PathParam("id") String id, @Context ContainerRequestContext ctx) {
        try (Connection conn = ds.getConnection()) {
            ShiftDto dto = findShiftById(conn, id);
            if (dto == null) {
                return Response.status(Response.Status.NOT_FOUND).entity("{\"error\":\"Passet finns inte\"}").build();
            }
            dto.setCoworkers(findCoworkers(conn, dto.getDate(), dto.getType(), dto.getEmployeeId()));
            return Response.ok(dto).build();
        } catch (Exception e) {
            return Response.serverError().entity("{\"error\":\"" + e.getMessage() + "\"}").build();
        }
    }

    @POST
    @Path("shifts/{id}/release")
    public Response release(@PathParam("id") String id, ReleaseRequest req, @Context ContainerRequestContext ctx) {
        String me = (String) ctx.getProperty("employeeId");
        if (req == null) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity("{\"error\":\"Ange om passet ska läggas ut för alla eller en kollega\"}").build();
        }

        String visibleTo = req.getVisibleTo();
        boolean toColleague = "COLLEAGUE".equals(visibleTo);
        if (!toColleague && !"ALL".equals(visibleTo)) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity("{\"error\":\"Välj ALL eller COLLEAGUE\"}").build();
        }
        if (toColleague && (req.getEmployeeId() == null || req.getEmployeeId().isBlank()
                || req.getEmployeeId().equals(me))) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity("{\"error\":\"Välj en annan aktiv kollega\"}").build();
        }
        if (req.getReason() != null && req.getReason().length() > 255) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity("{\"error\":\"Anledningen får vara högst 255 tecken\"}").build();
        }

        try (Connection conn = ds.getConnection()) {
            conn.setAutoCommit(false);
            ShiftDto shift = findShiftById(conn, id);
            if (shift == null) {
                return Response.status(Response.Status.NOT_FOUND).entity("{\"error\":\"Passet finns inte\"}").build();
            }
            if (!shift.getEmployeeId().equals(me)) {
                return Response.status(Response.Status.CONFLICT).entity("{\"error\":\"Det här passet är inte ditt\"}").build();
            }
            if ("RELEASED".equals(shift.getStatus())) {
                return Response.status(Response.Status.CONFLICT).entity("{\"error\":\"Passet är redan utlagt\"}").build();
            }

            String recipientName = null;
            if (toColleague) {
                try (PreparedStatement recipient = conn.prepareStatement(
                        "SELECT name FROM employees WHERE id = ? AND active = TRUE AND role <> 'ADMIN'")) {
                    recipient.setString(1, req.getEmployeeId());
                    try (ResultSet rs = recipient.executeQuery()) {
                        if (!rs.next()) {
                            return Response.status(Response.Status.BAD_REQUEST)
                                    .entity("{\"error\":\"Den valda kollegan är inte längre aktiv\"}").build();
                        }
                        recipientName = rs.getString("name");
                    }
                }
            }

            String sql = "UPDATE shifts SET status='RELEASED', release_reason=?, released_by=?, released_at=?, released_to=?, released_to_employee_id=? WHERE id=?";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, req.getReason());
                ps.setString(2, me);
                ps.setTimestamp(3, Timestamp.from(Instant.now()));
                ps.setString(4, visibleTo);
                ps.setString(5, toColleague ? req.getEmployeeId() : null);
                ps.setString(6, id);
                ps.executeUpdate();
            }

            String myName = getEmployeeName(conn, me);
            if (toColleague) {
                String swapId = "swap-" + UUID.randomUUID();
                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO swap_requests (id, shift_id, from_employee_id, to_employee_id, status) VALUES (?,?,?,?,'PENDING')")) {
                    ps.setString(1, swapId);
                    ps.setString(2, id);
                    ps.setString(3, me);
                    ps.setString(4, req.getEmployeeId());
                    ps.executeUpdate();
                }
                insertNotification(conn, req.getEmployeeId(), "SWAP_REQUEST",
                        myName + " vill ge dig ett pass", "Vill du ta passet?", swapId);
                AdminEventNotifications.insert(conn, "ADMIN_SWAP_REQUEST", "Passbyte väntar på svar",
                        myName + " vill lämna passet " + shift.getDate() + " " + shift.getStart() + "–" +
                                shift.getEnd() + " till " + recipientName + ".", swapId);
            } else {
                String releaseMessage = myName + " har lagt ut passet " + shift.getDate() + " "
                        + shift.getStart() + "–" + shift.getEnd() + ".";
                if (req.getReason() != null && !req.getReason().isBlank()) {
                    releaseMessage += " Anledning: " + req.getReason().trim();
                }
                try (PreparedStatement colleagues = conn.prepareStatement(
                        "SELECT id FROM employees WHERE active = TRUE AND role <> 'ADMIN' AND id <> ?")) {
                    colleagues.setString(1, me);
                    try (ResultSet rs = colleagues.executeQuery()) {
                        while (rs.next()) {
                            insertNotification(conn, rs.getString("id"), "SHIFT_RELEASED",
                                    "Nytt ledigt pass", releaseMessage, null);
                        }
                    }
                }
                AdminEventNotifications.insert(conn, "ADMIN_SHIFT_RELEASED", "Ett pass har lagts ut",
                        myName + " har lagt ut passet " + shift.getDate() + " " + shift.getStart() + "–" +
                                shift.getEnd() + " för alla kollegor.", null);
            }

            conn.commit();
            ShiftDto result = findShiftById(conn, id);
            result.setCoworkers(findCoworkers(conn, result.getDate(), result.getType(), result.getEmployeeId()));
            return Response.ok(result).build();
        } catch (Exception e) {
            return Response.serverError().entity("{\"error\":\"Passet kunde inte läggas ut\"}").build();
        }
    }

    @POST
    @Path("shifts/{id}/unrelease")
    public Response unrelease(@PathParam("id") String id, @Context ContainerRequestContext ctx) {
        String me = (String) ctx.getProperty("employeeId");
        try (Connection conn = ds.getConnection()) {
            ShiftDto shift = findShiftById(conn, id);
            if (shift == null) {
                return Response.status(Response.Status.NOT_FOUND).entity("{\"error\":\"Passet finns inte\"}").build();
            }
            if (!shift.getEmployeeId().equals(me) || !"RELEASED".equals(shift.getStatus())) {
                return Response.status(Response.Status.CONFLICT)
                        .entity("{\"error\":\"Passet kan inte ångras – någon har redan tagit det\"}").build();
            }

            clearRelease(conn, id, "ASSIGNED");
            try (PreparedStatement ps = conn.prepareStatement("DELETE FROM swap_requests WHERE shift_id = ? AND status = 'PENDING'")) {
                ps.setString(1, id);
                ps.executeUpdate();
            }

            ShiftDto result = findShiftById(conn, id);
            result.setCoworkers(findCoworkers(conn, result.getDate(), result.getType(), result.getEmployeeId()));
            return Response.ok(result).build();
        } catch (Exception e) {
            return Response.serverError().entity("{\"error\":\"" + e.getMessage() + "\"}").build();
        }
    }

    @GET
    @Path("shifts/released")
    public Response releasedShifts(@Context ContainerRequestContext ctx) {
        String me = (String) ctx.getProperty("employeeId");
        String sql = "SELECT * FROM shifts WHERE status='RELEASED' AND employee_id != ? " +
                "AND (released_to = 'ALL' OR (released_to = 'COLLEAGUE' AND released_to_employee_id = ?)) " +
                "ORDER BY shift_date, start_time";
        try (Connection conn = ds.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, me);
            ps.setString(2, me);
            List<ShiftDto> shifts = new ArrayList<>();
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    ShiftDto dto = mapShift(rs, conn);
                    dto.setCoworkers(findCoworkers(conn, dto.getDate(), dto.getType(), dto.getEmployeeId()));
                    shifts.add(dto);
                }
            }
            return Response.ok(shifts).build();
        } catch (Exception e) {
            return Response.serverError().entity("{\"error\":\"" + e.getMessage() + "\"}").build();
        }
    }

    @POST
    @Path("shifts/{id}/claim")
    public Response claim(@PathParam("id") String id, @Context ContainerRequestContext ctx) {
        String me = (String) ctx.getProperty("employeeId");
        try (Connection conn = ds.getConnection()) {
            conn.setAutoCommit(false);
            ShiftDto shift = findShiftById(conn, id);
            if (shift == null) {
                return Response.status(Response.Status.NOT_FOUND).entity("{\"error\":\"Passet finns inte\"}").build();
            }
            if (!"RELEASED".equals(shift.getStatus())) {
                return Response.status(Response.Status.CONFLICT).entity("{\"error\":\"Passet är inte längre ledigt\"}").build();
            }

            String myRole = getEmployeeRole(conn, me);
            String ownerRole = getEmployeeRole(conn, shift.getEmployeeId());
            if (!myRole.equals(ownerRole)) {
                return Response.status(Response.Status.CONFLICT).entity("{\"error\":\"Du har inte samma roll som passinnehavaren\"}").build();
            }

            if (hasConflict(conn, me, shift.getDate(), shift.getStart(), shift.getEnd())) {
                return Response.status(Response.Status.CONFLICT).entity("{\"error\":\"Krockar med ditt befintliga pass\"}").build();
            }

            String prevOwner = shift.getEmployeeId();
            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE shifts SET employee_id=?, status='SWAPPED', release_reason=NULL, released_by=NULL, released_at=NULL, released_to=NULL, released_to_employee_id=NULL WHERE id=?")) {
                ps.setString(1, me);
                ps.setString(2, id);
                ps.executeUpdate();
            }
            try (PreparedStatement ps = conn.prepareStatement("DELETE FROM swap_requests WHERE shift_id = ? AND status = 'PENDING'")) {
                ps.setString(1, id);
                ps.executeUpdate();
            }

            String myName = getEmployeeName(conn, me);
            insertNotification(conn, prevOwner, "SHIFT_TAKEN", myName + " tog ditt pass", "Passet är inte längre ditt.", null);
            AdminEventNotifications.insert(conn, "ADMIN_SHIFT_TAKEN", "Ett ledigt pass har tagits",
                    myName + " tog passet " + shift.getDate() + " " + shift.getStart() + "–" +
                            shift.getEnd() + " från " + getEmployeeName(conn, prevOwner) + ".", null);

            conn.commit();
            ShiftDto result = findShiftById(conn, id);
            result.setCoworkers(findCoworkers(conn, result.getDate(), result.getType(), result.getEmployeeId()));
            return Response.ok(result).build();
        } catch (Exception e) {
            return Response.serverError().entity("{\"error\":\"" + e.getMessage() + "\"}").build();
        }
    }

    // ---- Helpers ----

    private ShiftDto findShiftById(Connection conn, String id) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("SELECT * FROM shifts WHERE id = ?")) {
            ps.setString(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;
                return mapShift(rs, conn);
            }
        }
    }

    private ShiftDto mapShift(ResultSet rs, Connection conn) throws SQLException {
        ShiftDto dto = new ShiftDto();
        dto.setId(rs.getString("id"));
        dto.setDate(rs.getDate("shift_date").toLocalDate().toString());
        dto.setType(rs.getString("type"));
        dto.setStart(rs.getTime("start_time").toLocalTime().toString());
        dto.setEnd(rs.getTime("end_time").toLocalTime().toString());
        dto.setEmployeeId(rs.getString("employee_id"));
        dto.setStatus(rs.getString("status"));
        dto.setReleaseReason(rs.getString("release_reason"));

        String releasedById = rs.getString("released_by");
        if (releasedById != null) {
            dto.setReleasedBy(findEmployee(conn, releasedById));
        }

        Timestamp releasedAt = rs.getTimestamp("released_at");
        if (releasedAt != null) {
            dto.setReleasedAt(releasedAt.toInstant().toString());
        }

        dto.setReleasedTo(rs.getString("released_to"));
        dto.setReleasedToEmployeeId(rs.getString("released_to_employee_id"));
        return dto;
    }

    private EmployeeDto findEmployee(Connection conn, String id) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("SELECT id, name FROM employees WHERE id = ?")) {
            ps.setString(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;
                return new EmployeeDto(rs.getString("id"), rs.getString("name"));
            }
        }
    }

    private List<EmployeeDto> findCoworkers(Connection conn, String date, String type, String excludeId) throws SQLException {
        String sql = "SELECT e.id, e.name FROM shifts s JOIN employees e ON s.employee_id = e.id " +
                "WHERE s.shift_date = ? AND s.type = ? AND s.employee_id != ? " +
                "AND e.active = TRUE AND e.role <> 'ADMIN' ORDER BY e.name";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setDate(1, Date.valueOf(date));
            ps.setString(2, type);
            ps.setString(3, excludeId);
            List<EmployeeDto> list = new ArrayList<>();
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new EmployeeDto(rs.getString("id"), rs.getString("name")));
                }
            }
            return list;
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

    private String getEmployeeRole(Connection conn, String id) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT role, active FROM employees WHERE id = ?")) {
            ps.setString(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getBoolean("active") ? rs.getString("role") : "";
            }
        }
    }

    private boolean hasConflict(Connection conn, String employeeId, String date, String start, String end) throws SQLException {
        String sql = "SELECT COUNT(*) FROM shifts WHERE employee_id = ? AND shift_date = ? AND start_time < ? AND end_time > ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, employeeId);
            ps.setDate(2, Date.valueOf(date));
            ps.setTime(3, Time.valueOf(end + ":00"));
            ps.setTime(4, Time.valueOf(start + ":00"));
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1) > 0;
            }
        }
    }

    private void clearRelease(Connection conn, String shiftId, String newStatus) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "UPDATE shifts SET status=?, release_reason=NULL, released_by=NULL, released_at=NULL, released_to=NULL, released_to_employee_id=NULL WHERE id=?")) {
            ps.setString(1, newStatus);
            ps.setString(2, shiftId);
            ps.executeUpdate();
        }
    }

    private void insertNotification(Connection conn, String recipientId, String type, String title, String body, String swapId) throws SQLException {
        String nId = "n-" + UUID.randomUUID();
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO notifications (id, employee_id, type, title, body, swap_id) VALUES (?,?,?,?,?,?)")) {
            ps.setString(1, nId);
            ps.setString(2, recipientId);
            ps.setString(3, type);
            ps.setString(4, title);
            ps.setString(5, body);
            ps.setString(6, swapId);
            ps.executeUpdate();
        }
    }
}
