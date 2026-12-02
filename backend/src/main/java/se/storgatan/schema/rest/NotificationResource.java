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
import se.storgatan.schema.dto.MarkReadRequest;
import se.storgatan.schema.dto.NotificationDto;
import se.storgatan.schema.entity.Notification;

import java.util.List;

@Path("/me/notifications")
@Secured
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class NotificationResource {

    @PersistenceContext(unitName = "default")
    private EntityManager em;

    @GET
    public Response getNotifications(@Context ContainerRequestContext ctx) {
        Long employeeId = (Long) ctx.getProperty(JwtFilter.EMPLOYEE_ID_PROPERTY);

        List<Notification> notifications = em.createQuery(
                        "SELECT n FROM Notification n WHERE n.employee.id = :eid ORDER BY n.createdAt DESC",
                        Notification.class)
                .setParameter("eid", employeeId)
                .getResultList();

        List<NotificationDto> dtos = notifications.stream()
                .map(NotificationDto::from)
                .toList();
        return Response.ok(dtos).build();
    }

    @POST
    @Path("/read")
    @Transactional
    public Response markRead(MarkReadRequest req,
                             @Context ContainerRequestContext ctx) {
        Long employeeId = (Long) ctx.getProperty(JwtFilter.EMPLOYEE_ID_PROPERTY);

        List<Long> ids = req.ids.stream().map(Long::parseLong).toList();

        em.createQuery("UPDATE Notification n SET n.read = true " +
                        "WHERE n.id IN :ids AND n.employee.id = :eid")
                .setParameter("ids", ids)
                .setParameter("eid", employeeId)
                .executeUpdate();

        return Response.ok().build();
    }
}
