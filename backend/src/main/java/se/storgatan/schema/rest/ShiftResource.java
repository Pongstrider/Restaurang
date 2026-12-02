package se.storgatan.schema.rest;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.*;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import se.storgatan.schema.auth.JwtFilter;
import se.storgatan.schema.auth.Secured;
import se.storgatan.schema.dto.EmployeeDto;
import se.storgatan.schema.dto.ReleaseRequest;
import se.storgatan.schema.dto.ShiftDto;
import se.storgatan.schema.entity.*;

import java.time.LocalDateTime;
import java.util.List;

@Path("/")
@Secured
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class ShiftResource {

    @PersistenceContext(unitName = "default")
    private EntityManager em;

    @GET
    @Path("me/shifts")
    public Response getMyShifts(@Context ContainerRequestContext ctx) {
        Long employeeId = (Long) ctx.getProperty(JwtFilter.EMPLOYEE_ID_PROPERTY);
        List<Shift> shifts = em.createQuery(
                        "SELECT s FROM Shift s WHERE s.employee.id = :eid AND s.date >= CURRENT_DATE ORDER BY s.date, s.startTime",
                        Shift.class)
                .setParameter("eid", employeeId)
                .getResultList();

        List<ShiftDto> dtos = shifts.stream()
                .map(s -> ShiftDto.from(s, getCoworkers(s)))
                .toList();
        return Response.ok(dtos).build();
    }

    @GET
    @Path("colleagues")
    public Response getColleagues(@Context ContainerRequestContext ctx) {
        Long employeeId = (Long) ctx.getProperty(JwtFilter.EMPLOYEE_ID_PROPERTY);
        List<EmployeeDto> dtos = em.createQuery(
                        "SELECT e FROM Employee e WHERE e.id != :eid ORDER BY e.name", Employee.class)
                .setParameter("eid", employeeId)
                .getResultList()
                .stream()
                .map(EmployeeDto::from)
                .toList();
        return Response.ok(dtos).build();
    }

    @GET
    @Path("shifts/{id}")
    public Response getShift(@PathParam("id") Long id) {
        Shift shift = em.find(Shift.class, id);
        if (shift == null) {
            return Response.status(Response.Status.NOT_FOUND).build();
        }
        return Response.ok(ShiftDto.from(shift, getCoworkers(shift))).build();
    }

    @POST
    @Path("shifts/{id}/release")
    @Transactional
    public Response releaseShift(@PathParam("id") Long id,
                                 ReleaseRequest req,
                                 @Context ContainerRequestContext ctx) {
        Long employeeId = (Long) ctx.getProperty(JwtFilter.EMPLOYEE_ID_PROPERTY);
        Shift shift = em.find(Shift.class, id);

        if (shift == null) {
            return Response.status(Response.Status.NOT_FOUND).build();
        }
        if (!shift.getEmployee().getId().equals(employeeId) || shift.getStatus() != ShiftStatus.ASSIGNED) {
            return Response.status(Response.Status.CONFLICT).build();
        }

        Employee me = em.find(Employee.class, employeeId);
        ReleaseVisibility visibility = ReleaseVisibility.valueOf(req.visibleTo);

        shift.setStatus(ShiftStatus.RELEASED);
        shift.setReleaseReason(req.reason);
        shift.setReleasedBy(me);
        shift.setReleasedAt(LocalDateTime.now());
        shift.setReleasedTo(visibility);

        if (visibility == ReleaseVisibility.COLLEAGUE && req.employeeId != null) {
            Employee target = em.find(Employee.class, Long.parseLong(req.employeeId));
            shift.setReleasedToEmployee(target);

            SwapRequest swap = new SwapRequest();
            swap.setShift(shift);
            swap.setFromEmployee(me);
            swap.setCreatedAt(LocalDateTime.now());
            em.persist(swap);

            createNotification(target, NotificationType.SWAP_REQUEST,
                    me.getName() + " vill byta pass",
                    me.getName() + " har lagt ut sitt pass " + shift.getDate() + " till dig.",
                    swap);
        }

        em.merge(shift);
        return Response.ok(ShiftDto.from(shift, getCoworkers(shift))).build();
    }

    @POST
    @Path("shifts/{id}/unrelease")
    @Transactional
    public Response unreleaseShift(@PathParam("id") Long id,
                                   @Context ContainerRequestContext ctx) {
        Long employeeId = (Long) ctx.getProperty(JwtFilter.EMPLOYEE_ID_PROPERTY);
        Shift shift = em.find(Shift.class, id);

        if (shift == null) {
            return Response.status(Response.Status.NOT_FOUND).build();
        }
        if (!shift.getEmployee().getId().equals(employeeId) || shift.getStatus() != ShiftStatus.RELEASED) {
            return Response.status(Response.Status.CONFLICT).build();
        }

        shift.setStatus(ShiftStatus.ASSIGNED);
        shift.setReleaseReason(null);
        shift.setReleasedBy(null);
        shift.setReleasedAt(null);
        shift.setReleasedTo(null);
        shift.setReleasedToEmployee(null);
        em.merge(shift);

        return Response.ok(ShiftDto.from(shift, getCoworkers(shift))).build();
    }

    @GET
    @Path("shifts/released")
    public Response getReleasedShifts(@Context ContainerRequestContext ctx) {
        Long employeeId = (Long) ctx.getProperty(JwtFilter.EMPLOYEE_ID_PROPERTY);

        List<Shift> shifts = em.createQuery(
                        "SELECT s FROM Shift s WHERE s.status = :status AND s.employee.id != :eid " +
                                "AND (s.releasedTo = :all OR (s.releasedTo = :colleague AND s.releasedToEmployee.id = :eid)) " +
                                "AND s.date >= CURRENT_DATE ORDER BY s.date, s.startTime",
                        Shift.class)
                .setParameter("status", ShiftStatus.RELEASED)
                .setParameter("eid", employeeId)
                .setParameter("all", ReleaseVisibility.ALL)
                .setParameter("colleague", ReleaseVisibility.COLLEAGUE)
                .getResultList();

        List<ShiftDto> dtos = shifts.stream()
                .map(s -> ShiftDto.from(s, getCoworkers(s)))
                .toList();
        return Response.ok(dtos).build();
    }

    @POST
    @Path("shifts/{id}/claim")
    @Transactional
    public Response claimShift(@PathParam("id") Long id,
                               @Context ContainerRequestContext ctx) {
        Long employeeId = (Long) ctx.getProperty(JwtFilter.EMPLOYEE_ID_PROPERTY);
        Shift shift = em.find(Shift.class, id);

        if (shift == null) {
            return Response.status(Response.Status.NOT_FOUND).build();
        }
        if (shift.getStatus() != ShiftStatus.RELEASED) {
            return Response.status(Response.Status.CONFLICT).build();
        }

        boolean hasConflict = !em.createQuery(
                        "SELECT s FROM Shift s WHERE s.employee.id = :eid AND s.date = :date " +
                                "AND s.startTime < :end AND s.endTime > :start", Shift.class)
                .setParameter("eid", employeeId)
                .setParameter("date", shift.getDate())
                .setParameter("start", shift.getStartTime())
                .setParameter("end", shift.getEndTime())
                .getResultList()
                .isEmpty();

        if (hasConflict) {
            return Response.status(Response.Status.CONFLICT).build();
        }

        Employee me = em.find(Employee.class, employeeId);
        Employee originalOwner = shift.getEmployee();

        shift.setEmployee(me);
        shift.setStatus(ShiftStatus.SWAPPED);
        em.merge(shift);

        createNotification(originalOwner, NotificationType.SHIFT_TAKEN,
                "Ditt pass har tagits",
                me.getName() + " har tagit ditt pass " + shift.getDate() + ".",
                null);

        return Response.ok(ShiftDto.from(shift, getCoworkers(shift))).build();
    }

    private List<EmployeeDto> getCoworkers(Shift shift) {
        return em.createQuery(
                        "SELECT DISTINCT s.employee FROM Shift s WHERE s.date = :date AND s.employee.id != :eid",
                        Employee.class)
                .setParameter("date", shift.getDate())
                .setParameter("eid", shift.getEmployee().getId())
                .getResultList()
                .stream()
                .map(EmployeeDto::from)
                .toList();
    }

    private void createNotification(Employee target, NotificationType type,
                                    String title, String body, SwapRequest swap) {
        Notification n = new Notification();
        n.setEmployee(target);
        n.setType(type);
        n.setTitle(title);
        n.setBody(body);
        n.setCreatedAt(LocalDateTime.now());
        n.setRead(false);
        n.setSwap(swap);
        em.persist(n);
    }
}
