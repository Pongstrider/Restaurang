package miun.se.restaurang.inventory;

import jakarta.annotation.Resource;
import jakarta.enterprise.context.ApplicationScoped;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

@ApplicationScoped
public class InventoryDao {
    @Resource(lookup = "jdbc/database")
    private DataSource dataSource;

    public List<InventoryItem> findInventory() throws SQLException {
        String sql = "SELECT g.ingrediens_id, g.namn, " +
                "COALESCE(i.`mängd_gram`, 0) AS amount_grams " +
                "FROM `Ingrediens` g LEFT JOIN `Inventory` i " +
                "ON i.ingrediens_id = g.ingrediens_id ORDER BY g.namn";
        List<InventoryItem> items = new ArrayList<>();

        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                InventoryItem item = new InventoryItem();
                item.setIngredientId(resultSet.getInt("ingrediens_id"));
                item.setName(resultSet.getString("namn"));
                item.setAmount(resultSet.getBigDecimal("amount_grams"));
                items.add(item);
            }
        }
        return items;
    }

    public List<ShoppingItem> findActivePurchases() throws SQLException {
        String sql = "SELECT p.id, g.namn, p.`mängd_gram` AS amount_grams, " +
                "p.inköpsdatum AS purchase_date, p.status " +
                "FROM `Inköpslista` p JOIN `Ingrediens` g " +
                "ON g.ingrediens_id = p.ingrediens_id " +
                "WHERE p.status = 'PLANERAD' ORDER BY p.inköpsdatum, p.id";
        List<ShoppingItem> items = new ArrayList<>();

        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                ShoppingItem item = new ShoppingItem();
                item.setId(resultSet.getInt("id"));
                item.setName(resultSet.getString("namn"));
                item.setAmount(resultSet.getBigDecimal("amount_grams"));
                Timestamp purchaseDate = resultSet.getTimestamp("purchase_date");
                item.setPurchaseDate(purchaseDate == null ? null : purchaseDate.toLocalDateTime());
                item.setStatus(resultSet.getString("status"));
                items.add(item);
            }
        }
        return items;
    }

    public List<UsedIngredientItem> findUsedIngredients() throws SQLException {
        String sql = "SELECT g.namn, u.`mängd_gram` AS amount_grams, " +
                "u.senast_nollstalld AS last_reset " +
                "FROM `Använda_ingredienser` u JOIN `Ingrediens` g " +
                "ON g.ingrediens_id = u.ingrediens_id ORDER BY g.namn";
        List<UsedIngredientItem> items = new ArrayList<>();

        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                UsedIngredientItem item = new UsedIngredientItem();
                item.setName(resultSet.getString("namn"));
                item.setAmount(resultSet.getBigDecimal("amount_grams"));
                Timestamp lastReset = resultSet.getTimestamp("last_reset");
                item.setLastReset(lastReset == null ? null : lastReset.toLocalDateTime());
                items.add(item);
            }
        }
        return items;
    }

    public void createIngredient(String name) throws SQLException {
        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);
            try {
                ensureIngredientAndInventory(connection, name);
                connection.commit();
            } catch (SQLException exception) {
                rollback(connection, exception);
                throw exception;
            }
        }
    }

    public boolean deleteIngredient(int ingredientId) throws SQLException {
        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);
            try {
                if (hasReference(connection,
                        "SELECT 1 FROM recept_ingredienser WHERE ingrediens_id = ? LIMIT 1", ingredientId) ||
                        hasReference(connection, "SELECT 1 FROM `Inköpslista` " +
                                "WHERE ingrediens_id = ? AND status = 'GENOMFORD' LIMIT 1", ingredientId)) {
                    connection.rollback();
                    return false;
                }
                deleteByIngredient(connection, "DELETE FROM `Inköpslista` WHERE ingrediens_id = ?", ingredientId);
                deleteByIngredient(connection, "DELETE FROM `Inventory` WHERE ingrediens_id = ?", ingredientId);
                deleteByIngredient(connection,
                        "DELETE FROM `Använda_ingredienser` WHERE ingrediens_id = ?", ingredientId);
                boolean deleted = deleteByIngredient(connection,
                        "DELETE FROM `Ingrediens` WHERE ingrediens_id = ?", ingredientId) == 1;
                connection.commit();
                return deleted;
            } catch (SQLException exception) {
                rollback(connection, exception);
                throw exception;
            }
        }
    }

    private boolean hasReference(Connection connection, String sql, int ingredientId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, ingredientId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next();
            }
        }
    }

    private int deleteByIngredient(Connection connection, String sql, int ingredientId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, ingredientId);
            return statement.executeUpdate();
        }
    }

    public void createPurchase(String ingredientName, BigDecimal amount) throws SQLException {
        String sql = "INSERT INTO `Inköpslista` (ingrediens_id, `mängd_gram`, status) " +
                "VALUES (?, ?, 'PLANERAD')";
        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);
            try {
                int ingredientId = ensureIngredientAndInventory(connection, ingredientName);
                try (PreparedStatement statement = connection.prepareStatement(sql)) {
                    statement.setInt(1, ingredientId);
                    statement.setBigDecimal(2, amount);
                    statement.executeUpdate();
                }
                connection.commit();
            } catch (SQLException exception) {
                rollback(connection, exception);
                throw exception;
            }
        }
    }

    private int ensureIngredientAndInventory(Connection connection, String name) throws SQLException {
        String upsertIngredient = "INSERT INTO `Ingrediens` (namn) VALUES (?) " +
                "ON DUPLICATE KEY UPDATE namn = VALUES(namn)";
        try (PreparedStatement statement = connection.prepareStatement(upsertIngredient)) {
            statement.setString(1, name);
            statement.executeUpdate();
        }

        int ingredientId;
        String findIngredient = "SELECT ingrediens_id FROM `Ingrediens` WHERE namn = ? FOR UPDATE";
        try (PreparedStatement statement = connection.prepareStatement(findIngredient)) {
            statement.setString(1, name);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    throw new SQLException("Ingrediensen kunde inte hämtas efter att den skapats.");
                }
                ingredientId = resultSet.getInt("ingrediens_id");
            }
        }

        String ensureInventory = "INSERT INTO `Inventory` (ingrediens_id, `mängd_gram`) VALUES (?, 0) " +
                "ON DUPLICATE KEY UPDATE ingrediens_id = VALUES(ingrediens_id)";
        try (PreparedStatement statement = connection.prepareStatement(ensureInventory)) {
            statement.setInt(1, ingredientId);
            statement.executeUpdate();
        }
        return ingredientId;
    }

    public void updateInventoryAmount(int ingredientId, BigDecimal amount) throws SQLException {
        String sql = "INSERT INTO `Inventory` (ingrediens_id, `mängd_gram`) VALUES (?, ?) " +
                "ON DUPLICATE KEY UPDATE `mängd_gram` = VALUES(`mängd_gram`)";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, ingredientId);
            statement.setBigDecimal(2, amount);
            statement.executeUpdate();
        }
    }

    public void updatePurchaseAmount(int purchaseId, BigDecimal amount) throws SQLException {
        String sql = "UPDATE `Inköpslista` SET `mängd_gram` = ? " +
                "WHERE id = ? AND status = 'PLANERAD'";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setBigDecimal(1, amount);
            statement.setInt(2, purchaseId);
            if (statement.executeUpdate() != 1) {
                throw new SQLException("Inköpet är inte längre aktivt.");
            }
        }
    }

    public int completePendingPurchases() throws SQLException {
        String sql = "UPDATE `Inköpslista` SET status = 'GENOMFORD' WHERE status = 'PLANERAD'";
        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                int completed = statement.executeUpdate();
                connection.commit();
                return completed;
            } catch (SQLException exception) {
                rollback(connection, exception);
                throw exception;
            }
        }
    }

    public void resetUsageStatistics() throws SQLException {
        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);
            try (CallableStatement statement = connection.prepareCall("CALL nollstall_anvandningsstatistik()")) {
                statement.execute();
                connection.commit();
            } catch (SQLException exception) {
                rollback(connection, exception);
                throw exception;
            }
        }
    }

    private void rollback(Connection connection, SQLException originalException) {
        try {
            connection.rollback();
        } catch (SQLException rollbackException) {
            originalException.addSuppressed(rollbackException);
        }
    }
}