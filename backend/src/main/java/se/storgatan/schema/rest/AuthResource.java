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
import se.storgatan.schema.auth.JwtUtil;
import se.storgatan.schema.auth.PasswordUtil;
import se.storgatan.schema.auth.Secured;
import se.storgatan.schema.dto.*;
import se.storgatan.schema.entity.Employee;

import java.util.List;

@Path("/auth")
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class AuthResource {

    @PersistenceContext(unitName = "default")
    private EntityManager em;

    @POST
    @Path("/login")
    public Response login(LoginRequest req) {
        List<Employee> results = em.createQuery(
                        "SELECT e FROM Employee e WHERE e.email = :email", Employee.class)
                .setParameter("email", req.email)
                .getResultList();

        if (results.isEmpty()) {
            return Response.status(Response.Status.UNAUTHORIZED).build();
        }

        Employee employee = results.get(0);
        if (!PasswordUtil.verify(req.password, employee.getPasswordHash())) {
            return Response.status(Response.Status.UNAUTHORIZED).build();
        }

        LoginResponse resp = new LoginResponse();
        resp.token = JwtUtil.generateToken(employee.getId());
        resp.employee = EmployeeDto.from(employee);
        return Response.ok(resp).build();
    }

    @POST
    @Path("/password")
    @Secured
    @Transactional
    public Response changePassword(ChangePasswordRequest req,
                                   @Context ContainerRequestContext ctx) {
        Long employeeId = (Long) ctx.getProperty(JwtFilter.EMPLOYEE_ID_PROPERTY);
        Employee employee = em.find(Employee.class, employeeId);

        if (!PasswordUtil.verify(req.currentPassword, employee.getPasswordHash())) {
            return Response.status(Response.Status.UNAUTHORIZED).build();
        }

        employee.setPasswordHash(PasswordUtil.hash(req.newPassword));
        em.merge(employee);
        return Response.ok().build();
    }
}
