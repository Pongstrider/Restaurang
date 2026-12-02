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
import se.storgatan.schema.dto.DeviceTokenRequest;
import se.storgatan.schema.entity.DeviceToken;
import se.storgatan.schema.entity.Employee;

import java.util.List;

@Path("/me/device-token")
@Secured
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class DeviceTokenResource {

    @PersistenceContext(unitName = "default")
    private EntityManager em;

    @POST
    @Transactional
    public Response registerToken(DeviceTokenRequest req,
                                  @Context ContainerRequestContext ctx) {
        Long employeeId = (Long) ctx.getProperty(JwtFilter.EMPLOYEE_ID_PROPERTY);

        List<DeviceToken> existing = em.createQuery(
                        "SELECT dt FROM DeviceToken dt WHERE dt.employee.id = :eid AND dt.fcmToken = :token",
                        DeviceToken.class)
                .setParameter("eid", employeeId)
                .setParameter("token", req.fcmToken)
                .getResultList();

        if (existing.isEmpty()) {
            DeviceToken dt = new DeviceToken();
            dt.setEmployee(em.find(Employee.class, employeeId));
            dt.setFcmToken(req.fcmToken);
            em.persist(dt);
        }

        return Response.ok().build();
    }
}
