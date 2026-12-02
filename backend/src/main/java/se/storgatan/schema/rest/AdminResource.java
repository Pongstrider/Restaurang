package se.storgatan.schema.rest;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import se.storgatan.schema.auth.AdminOnly;
import se.storgatan.schema.auth.Secured;
import se.storgatan.schema.dto.CreateShiftRequest;
import se.storgatan.schema.dto.EmployeeDto;
import se.storgatan.schema.dto.ShiftDto;
import se.storgatan.schema.entity.*;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.List;

@Path("/admin")
@Secured
@AdminOnly
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class AdminResource {

    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");

    @PersistenceContext(unitName = "default")
    private EntityManager em;

    @GET
    @Path("/employees")
    public Response getEmployees() {
        List<EmployeeDto> dtos = em.createQuery("SELECT e FROM Employee e ORDER BY e.name", Employee.class)
                .getResultList()
                .stream()
                .map(EmployeeDto::from)
                .toList();
        return Response.ok(dtos).build();
    }

    @GET
    @Path("/shifts")
    public Response getShifts(@QueryParam("from") String from,
                              @QueryParam("to") String to) {
        LocalDate fromDate = from != null ? LocalDate.parse(from) : LocalDate.now();
        LocalDate toDate = to != null ? LocalDate.parse(to) : fromDate.plusDays(7);

        List<Shift> shifts = em.createQuery(
                        "SELECT s FROM Shift s WHERE s.date >= :from AND s.date <= :to ORDER BY s.date, s.startTime, s.employee.name",
                        Shift.class)
                .setParameter("from", fromDate)
                .setParameter("to", toDate)
                .getResultList();

        List<ShiftDto> dtos = shifts.stream()
                .map(s -> ShiftDto.from(s, Collections.emptyList()))
                .toList();
        return Response.ok(dtos).build();
    }

    @POST
    @Path("/shifts")
    @Transactional
    public Response createShift(CreateShiftRequest req) {
        Employee employee = em.find(Employee.class, Long.parseLong(req.employeeId));
        if (employee == null) {
            return Response.status(Response.Status.NOT_FOUND).build();
        }

        Shift shift = new Shift();
        shift.setDate(LocalDate.parse(req.date));
        shift.setType(ShiftType.valueOf(req.type));
        shift.setStartTime(LocalTime.parse(req.start, TIME_FMT));
        shift.setEndTime(LocalTime.parse(req.end, TIME_FMT));
        shift.setEmployee(employee);
        shift.setStatus(ShiftStatus.ASSIGNED);
        em.persist(shift);
        em.flush();

        return Response.status(Response.Status.CREATED)
                .entity(ShiftDto.from(shift, Collections.emptyList()))
                .build();
    }

    @DELETE
    @Path("/shifts/{id}")
    @Transactional
    public Response deleteShift(@PathParam("id") Long id) {
        Shift shift = em.find(Shift.class, id);
        if (shift == null) {
            return Response.status(Response.Status.NOT_FOUND).build();
        }
        em.remove(shift);
        return Response.ok().build();
    }
}
