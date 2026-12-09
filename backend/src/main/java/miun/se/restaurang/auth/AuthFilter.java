package miun.se.restaurang.auth;

import jakarta.inject.Inject;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerRequestFilter;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.Provider;

@Provider
public class AuthFilter implements ContainerRequestFilter {

    @Inject
    private TokenStore tokenStore;

    @Override
    public void filter(ContainerRequestContext ctx) {
        String path = ctx.getUriInfo().getPath();
        if (path.equals("auth/login") || path.equals("auth/login/")
                || path.equals("auth/admin-login") || path.equals("auth/admin-login/")) {
            return;
        }

        String auth = ctx.getHeaderString("Authorization");
        if (auth == null || !auth.startsWith("Bearer ")) {
            ctx.abortWith(Response.status(Response.Status.UNAUTHORIZED)
                    .entity("{\"error\":\"Token saknas\"}")
                    .build());
            return;
        }

        String token = auth.substring(7);
        String employeeId = tokenStore.getEmployeeId(token);
        if (employeeId == null) {
            ctx.abortWith(Response.status(Response.Status.UNAUTHORIZED)
                    .entity("{\"error\":\"Ogiltig token\"}")
                    .build());
            return;
        }

        ctx.setProperty("employeeId", employeeId);
    }
}
