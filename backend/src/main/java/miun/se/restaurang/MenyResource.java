package miun.se.restaurang;

import jakarta.annotation.Resource;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.CacheControl;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

@Path("meny")
public class MenyResource {
    private static final Logger LOG = Logger.getLogger(MenyResource.class.getName());

    @Resource(lookup = "jdbc/database")
    private DataSource dataSource;

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    public Response hamtaMeny() {
        Map<Integer, Meny> ratter = new LinkedHashMap<>();
        String sql = """
            SELECT r.id, r.namn, r.pris, COALESCE(r.beskrivning, '') AS beskrivning,
                   COALESCE(k.namn, '') AS kategori, a.typ, a.namn AS alternativ
            FROM meny_ratter r
            LEFT JOIN meny_kategorier k ON k.id = r.kategori_id
            LEFT JOIN (
                SELECT ratt_id, namn, 1 AS typ FROM ratt_stekgrader
                UNION ALL
                SELECT ratt_id, namn, 2 AS typ FROM ratt_tillbehor
            ) a ON a.ratt_id = r.id
            ORDER BY r.id, a.typ, a.namn
            """;

        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                int id = rs.getInt("id");
                Meny ratt = ratter.get(id);
                if (ratt == null) {
                    ratt = new Meny(id, rs.getString("namn"), rs.getInt("pris"));
                    ratt.setBeskrivning(rs.getString("beskrivning"));
                    ratt.setKategori(rs.getString("kategori"));
                    ratter.put(id, ratt);
                }
                switch (rs.getInt("typ")) {
                    case 1 -> ratt.getStekgrader().add(rs.getString("alternativ"));
                    case 2 -> ratt.getTillbehor().add(rs.getString("alternativ"));
                    default -> { }
                }
            }

            CacheControl cache = new CacheControl();
            cache.setNoStore(true);
            return Response.ok(List.copyOf(ratter.values())).cacheControl(cache).build();
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "Kunde inte läsa restaurangmenyn", e);
            return Response.serverError().entity(Map.of("message", "Kunde inte läsa menyn.")).build();
        }
    }
}
