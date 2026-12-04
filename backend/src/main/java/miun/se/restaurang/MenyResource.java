package miun.se.restaurang;

import jakarta.annotation.Resource;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;

@Path("meny")
public class MenyResource {

    @Resource(lookup = "jdbc/database")
    private DataSource dataSource;

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    public Response hamtaMeny() {
        List<Meny> ratter = new ArrayList<>();

        String sql = "SELECT id, namn, pris FROM meny_ratter";

        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                ratter.add(new Meny(
                        rs.getInt("id"),
                        rs.getString("namn"),
                        rs.getInt("pris")));
            }
            return Response.ok(ratter).build();

        } catch (Exception e) {
            return Response.serverError().entity("Error BD: " + e.getMessage()).build();
        }
    }
}