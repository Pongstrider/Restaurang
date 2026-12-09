package miun.se.restaurang.rest;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.UUID;

/** Persists shift activity for every account that can administer the schedule. */
final class AdminEventNotifications {
    private AdminEventNotifications() {}

    static void insert(Connection conn, String type, String title, String body, String swapId)
            throws SQLException {
        java.util.List<String> adminIds = new java.util.ArrayList<>();
        try (PreparedStatement admins = conn.prepareStatement(
                "SELECT id FROM employees WHERE role = 'ADMIN' AND active = TRUE");
             ResultSet rs = admins.executeQuery()) {
            while (rs.next()) adminIds.add(rs.getString("id"));
        }

        for (String adminId : adminIds) {
            try (PreparedStatement insert = conn.prepareStatement(
                    "INSERT INTO notifications (id, employee_id, type, title, body, swap_id) VALUES (?,?,?,?,?,?)")) {
                insert.setString(1, "n-" + UUID.randomUUID());
                insert.setString(2, adminId);
                insert.setString(3, type);
                insert.setString(4, title);
                insert.setString(5, body);
                insert.setString(6, swapId);
                insert.executeUpdate();
            }
        }
    }
}