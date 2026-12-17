package miun.se.restaurang.review;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.Resource;
import jakarta.ejb.Singleton;
import jakarta.ejb.Startup;

import javax.sql.DataSource;
import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.util.Base64;

@Singleton
@Startup
public class ReviewSettingsInitializer {

    private static final String[] SETTINGS = {
            "qr_key_food",
            "qr_key_music",
            "review_ip_salt"
    };

    @Resource(lookup = "jdbc/database")
    private DataSource dataSource;

    @PostConstruct
    public void initialize() {
        String sql = "INSERT IGNORE INTO settings (setting_key, setting_value) VALUES (?, ?)";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            for (String key : SETTINGS) {
                statement.setString(1, key);
                statement.setString(2, randomToken());
                statement.executeUpdate();
            }
        } catch (Exception e) {
            throw new IllegalStateException("Recensionsinställningar kunde inte initieras.", e);
        }
    }

    private String randomToken() {
        byte[] bytes = new byte[24];
        new SecureRandom().nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
