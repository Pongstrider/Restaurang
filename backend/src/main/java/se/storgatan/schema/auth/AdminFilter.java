package se.storgatan.schema.auth;

import jakarta.annotation.Priority;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.ws.rs.Priorities;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerRequestFilter;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.Provider;
import se.storgatan.schema.entity.Employee;

@AdminOnly
@Provider
@Priority(Priorities.AUTHORIZATION)
public class AdminFilter implements ContainerRequestFilter {

    @PersistenceContext(unitName = "default")
    private EntityManager em;

    @Override
    public void filter(ContainerRequestContext ctx) {
        Long employeeId = (Long) ctx.getProperty(JwtFilter.EMPLOYEE_ID_PROPERTY);
        if (employeeId == null) {
            ctx.abortWith(Response.status(Response.Status.UNAUTHORIZED).build());
            return;
        }

        Employee emp = em.find(Employee.class, employeeId);
        if (emp == null || !emp.isAdmin()) {
            ctx.abortWith(Response.status(Response.Status.FORBIDDEN).build());
        }
    }
}
