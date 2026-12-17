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
        java.util.List<String> managerIds = new java.util.ArrayList<>();
        try (PreparedStatement managers = conn.prepareStatement(
                "SELECT id FROM employees WHERE role IN ('ADMIN', 'MANAGER') AND active = TRUE");
             ResultSet rs = managers.executeQuery()) {
            while (rs.next()) managerIds.add(rs.getString("id"));
        }

        for (String managerId : managerIds) {
            try (PreparedStatement insert = conn.prepareStatement(
                    "INSERT INTO notifications (id, employee_id, type, title, body, swap_id) VALUES (?,?,?,?,?,?)")) {
                insert.setString(1, "n-" + UUID.randomUUID());
                insert.setString(2, managerId);
                insert.setString(3, type);
                insert.setString(4, title);
                insert.setString(5, body);
                insert.setString(6, swapId);
                insert.executeUpdate();
            }
        }
    }
}