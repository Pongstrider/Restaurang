package miun.se.restaurang.rest;

import jakarta.annotation.Resource;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;

import miun.se.restaurang.dto.EmployeeDto;

@Path("colleagues")
@Produces(MediaType.APPLICATION_JSON)
public class ColleagueResource {

    @Resource(lookup = "jdbc/database")
    private DataSource ds;

    @GET
    public Response colleagues(@Context ContainerRequestContext ctx) {
        String me = (String) ctx.getProperty("employeeId");
        String sql = "SELECT id, name FROM employees " +
                "WHERE id != ? AND active = TRUE AND role <> 'ADMIN' ORDER BY name";
        try (Connection conn = ds.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, me);
            List<EmployeeDto> list = new ArrayList<>();
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new EmployeeDto(rs.getString("id"), rs.getString("name")));
                }
            }
            return Response.ok(list).build();
        } catch (Exception e) {
            return Response.serverError().entity("{\"error\":\"" + e.getMessage() + "\"}").build();
        }
    }
}
