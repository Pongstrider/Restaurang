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
import se.storgatan.schema.dto.ShiftDto;
import se.storgatan.schema.dto.SwapRequestDto;
import se.storgatan.schema.entity.*;

import java.time.LocalDateTime;
import java.util.List;

@Path("/swaps")
@Secured
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class SwapResource {

    @PersistenceContext(unitName = "default")
    private EntityManager em;

    @GET
    @Path("/incoming")
    public Response getIncoming(@Context ContainerRequestContext ctx) {
        Long employeeId = (Long) ctx.getProperty(JwtFilter.EMPLOYEE_ID_PROPERTY);

        List<SwapRequest> swaps = em.createQuery(
                        "SELECT sr FROM SwapRequest sr WHERE sr.shift.releasedToEmployee.id = :eid " +
                                "AND sr.shift.status = :status ORDER BY sr.createdAt DESC",
                        SwapRequest.class)
                .setParameter("eid", employeeId)
                .setParameter("status", ShiftStatus.RELEASED)
                .getResultList();

        List<SwapRequestDto> dtos = swaps.stream()
                .map(sr -> SwapRequestDto.from(sr, getCoworkers(sr.getShift())))
                .toList();
        return Response.ok(dtos).build();
    }

    @POST
    @Path("/{id}/accept")
    @Transactional
    public Response accept(@PathParam("id") Long id,
                           @Context ContainerRequestContext ctx) {
        Long employeeId = (Long) ctx.getProperty(JwtFilter.EMPLOYEE_ID_PROPERTY);
        SwapRequest swap = em.find(SwapRequest.class, id);

        if (swap == null) {
            return Response.status(Response.Status.NOT_FOUND).build();
        }

        Shift shift = swap.getShift();
        if (shift.getStatus() != ShiftStatus.RELEASED) {
            return Response.status(Response.Status.CONFLICT).build();
        }

        Employee me = em.find(Employee.class, employeeId);
        Employee originalOwner = shift.getEmployee();

        shift.setEmployee(me);
        shift.setStatus(ShiftStatus.SWAPPED);
        em.merge(shift);

        Notification n = new Notification();
        n.setEmployee(originalOwner);
        n.setType(NotificationType.SWAP_ACCEPTED);
        n.setTitle("Byte accepterat");
        n.setBody(me.getName() + " har accepterat att ta ditt pass " + shift.getDate() + ".");
        n.setCreatedAt(LocalDateTime.now());
        n.setRead(false);
        n.setSwap(swap);
        em.persist(n);

        return Response.ok(ShiftDto.from(shift, getCoworkers(shift))).build();
    }

    @POST
    @Path("/{id}/decline")
    @Transactional
    public Response decline(@PathParam("id") Long id,
                            @Context ContainerRequestContext ctx) {
        Long employeeId = (Long) ctx.getProperty(JwtFilter.EMPLOYEE_ID_PROPERTY);
        SwapRequest swap = em.find(SwapRequest.class, id);

        if (swap == null) {
            return Response.status(Response.Status.NOT_FOUND).build();
        }

        Shift shift = swap.getShift();
        Employee originalOwner = shift.getEmployee();

        shift.setStatus(ShiftStatus.ASSIGNED);
        shift.setReleasedTo(null);
        shift.setReleasedToEmployee(null);
        shift.setReleaseReason(null);
        shift.setReleasedBy(null);
        shift.setReleasedAt(null);
        em.merge(shift);

        Employee me = em.find(Employee.class, employeeId);

        Notification n = new Notification();
        n.setEmployee(originalOwner);
        n.setType(NotificationType.SWAP_DECLINED);
        n.setTitle("Byte avböjt");
        n.setBody(me.getName() + " har avböjt ditt pass " + shift.getDate() + ".");
        n.setCreatedAt(LocalDateTime.now());
        n.setRead(false);
        n.setSwap(swap);
        em.persist(n);

        return Response.ok().build();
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
}
