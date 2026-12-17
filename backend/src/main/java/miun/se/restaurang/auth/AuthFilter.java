package miun.se.restaurang.auth;

import jakarta.annotation.Resource;
import jakarta.inject.Inject;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerRequestFilter;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.Provider;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

@Provider
public class AuthFilter implements ContainerRequestFilter {

    @Inject
    private TokenStore tokenStore;

    @Resource(lookup = "jdbc/database")
    private DataSource dataSource;

    @Override
    public void filter(ContainerRequestContext ctx) {
        String path = ctx.getUriInfo().getPath();
        if (isPublicPath(path) || path.equals("auth/login") || path.equals("auth/login/")
                || path.equals("auth/admin-login") || path.equals("auth/admin-login/")) {
            return;
        }

        String auth = ctx.getHeaderString("Authorization");
        if (auth == null || !auth.startsWith("Bearer ")) {
            abort(ctx, Response.Status.UNAUTHORIZED, "{\"error\":\"Token saknas\"}");
            return;
        }

        String employeeId = tokenStore.getEmployeeId(auth.substring(7));
        if (employeeId == null) {
            abort(ctx, Response.Status.UNAUTHORIZED, "{\"error\":\"Ogiltig token\"}");
            return;
        }

        ctx.setProperty("employeeId", employeeId);
        if (isAdminPath(path)) {
            requireAdmin(ctx, employeeId);
        }
    }

    private boolean isPublicPath(String path) {
        return "meny".equals(path) || path.startsWith("meny/")
                || "public".equals(path) || path.startsWith("public/");
    }

    private boolean isAdminPath(String path) {
        return "admin".equals(path) || path.startsWith("admin/");
    }

    private void requireAdmin(ContainerRequestContext ctx, String employeeId) {
        String sql = "SELECT role, active FROM employees WHERE id = ?";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, employeeId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next() || !rs.getBoolean("active") || !"ADMIN".equals(rs.getString("role"))) {
                    abort(ctx, Response.Status.FORBIDDEN,
                            "{\"error\":\"Bara administratörer har åtkomst\"}");
                }
            }
        } catch (Exception e) {
            abort(ctx, Response.Status.INTERNAL_SERVER_ERROR,
                    "{\"error\":\"Behörigheten kunde inte kontrolleras\"}");
        }
    }

    private void abort(ContainerRequestContext ctx, Response.Status status, String body) {
        ctx.abortWith(Response.status(status)
                .type("application/json")
                .entity(body)
                .build());
    }
}
