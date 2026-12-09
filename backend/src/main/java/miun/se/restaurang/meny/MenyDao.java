package miun.se.restaurang.meny;

import jakarta.annotation.Resource;
import jakarta.enterprise.context.ApplicationScoped;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

@ApplicationScoped
public class MenyDao {
    private static final String DISH_SELECT = "SELECT r.id, r.namn, r.pris, r.beskrivning, " +
            "COALESCE(k.namn, 'Övrigt') AS category_name, " +
            "(SELECT GROUP_CONCAT(CONCAT(g.namn, ' (', ri.`mängd_gram`, ' g)') " +
            "ORDER BY g.namn SEPARATOR ', ') FROM recept_ingredienser ri " +
            "JOIN `Ingrediens` g ON g.ingrediens_id = ri.ingrediens_id WHERE ri.ratt_id = r.id) " +
            "AS recipe_contents, " +
            "(SELECT GROUP_CONCAT(s.namn ORDER BY s.namn SEPARATOR ', ') " +
            "FROM ratt_stekgrader s WHERE s.ratt_id = r.id) AS steak_grades, " +
            "(SELECT GROUP_CONCAT(t.namn ORDER BY t.namn SEPARATOR ', ') " +
            "FROM ratt_tillbehor t WHERE t.ratt_id = r.id) AS accompaniments, " +
            "(mv.ratt_id IS NOT NULL) AS in_menu " +
            "FROM meny_ratter r LEFT JOIN meny_kategorier k ON k.id = r.kategori_id " +
            "LEFT JOIN menyval mv ON mv.ratt_id = r.id ";

    @Resource(lookup = "jdbc/database")
    private DataSource dataSource;

    public List<MenyRatt> findSavedDishes() throws SQLException {
        String sql = DISH_SELECT +
                "ORDER BY COALESCE(k.id, 2147483647), r.namn, r.id";
        return loadDishes(sql);
    }

    public List<MenyRatt> findMenuDishes() throws SQLException {
        String sql = DISH_SELECT +
                "WHERE mv.ratt_id IS NOT NULL " +
                "ORDER BY COALESCE(k.id, 2147483647), r.namn, r.id";
        return loadDishes(sql);
    }

    public List<MenyRatt> findPublishedDishes() throws SQLException {
        String sql = DISH_SELECT +
                "JOIN publicerad_menyval pm ON pm.ratt_id = r.id " +
                "ORDER BY COALESCE(k.id, 2147483647), r.namn, r.id";
        return loadDishes(sql);
    }

    public List<MenyOption> findCategories() throws SQLException {
        return findOptions("SELECT id, namn FROM meny_kategorier ORDER BY namn");
    }

    public List<MenyOption> findIngredients() throws SQLException {
        return findOptions("SELECT ingrediens_id AS id, namn FROM `Ingrediens` ORDER BY namn");
    }

    public void addDishToMenu(int dishId) throws SQLException {
        String sql = "INSERT INTO menyval (ratt_id) " +
                "SELECT id FROM meny_ratter WHERE id = ? " +
                "ON DUPLICATE KEY UPDATE ratt_id = VALUES(ratt_id)";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, dishId);
            statement.executeUpdate();
        }
    }

    public void removeDishFromMenu(int dishId) throws SQLException {
        String sql = "DELETE FROM menyval WHERE ratt_id = ?";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, dishId);
            statement.executeUpdate();
        }
    }

    public int createDish(String name, int price, String description, Integer categoryId,
                          List<ReceptIngrediensInput> recipeIngredients) throws SQLException {
        String dishSql = "INSERT INTO meny_ratter (namn, pris, beskrivning, kategori_id) VALUES (?, ?, ?, ?)";
        String recipeSql = "INSERT INTO recept_ingredienser (ratt_id, ingrediens_id, `mängd_gram`) " +
                "VALUES (?, ?, ?)";
        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);
            try {
                int dishId;
                try (PreparedStatement statement = connection.prepareStatement(dishSql,
                        PreparedStatement.RETURN_GENERATED_KEYS)) {
                    statement.setString(1, name);
                    statement.setInt(2, price);
                    if (description == null || description.isBlank()) {
                        statement.setNull(3, java.sql.Types.VARCHAR);
                    } else {
                        statement.setString(3, description);
                    }
                    if (categoryId == null) {
                        statement.setNull(4, java.sql.Types.INTEGER);
                    } else {
                        statement.setInt(4, categoryId);
                    }
                    if (statement.executeUpdate() != 1) {
                        throw new SQLException("The dish could not be inserted.");
                    }
                    try (ResultSet keys = statement.getGeneratedKeys()) {
                        if (!keys.next()) {
                            throw new SQLException("The database did not return the new dish ID.");
                        }
                        dishId = keys.getInt(1);
                    }
                }

                if (recipeIngredients != null && !recipeIngredients.isEmpty()) {
                    try (PreparedStatement statement = connection.prepareStatement(recipeSql)) {
                        for (ReceptIngrediensInput ingredient : recipeIngredients) {
                            statement.setInt(1, dishId);
                            statement.setInt(2, ingredient.getIngredientId());
                            statement.setBigDecimal(3, ingredient.getAmountGrams());
                            statement.addBatch();
                        }
                        statement.executeBatch();
                    }
                }
                connection.commit();
                return dishId;
            } catch (SQLException exception) {
                rollback(connection, exception);
                throw exception;
            }
        }
    }

    public void publishCurrentMenu() throws SQLException {
        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);
            try (PreparedStatement clear = connection.prepareStatement("DELETE FROM publicerad_menyval");
                 PreparedStatement publish = connection.prepareStatement(
                         "INSERT INTO publicerad_menyval (ratt_id) SELECT ratt_id FROM menyval")) {
                clear.executeUpdate();
                publish.executeUpdate();
                connection.commit();
            } catch (SQLException exception) {
                rollback(connection, exception);
                throw exception;
            }
        }
    }

    private List<MenyRatt> loadDishes(String sql) throws SQLException {
        List<MenyRatt> dishes = new ArrayList<>();
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                MenyRatt dish = new MenyRatt();
                dish.setId(resultSet.getInt("id"));
                dish.setName(resultSet.getString("namn"));
                dish.setPrice(resultSet.getInt("pris"));
                dish.setDescription(resultSet.getString("beskrivning"));
                dish.setCategoryName(resultSet.getString("category_name"));
                dish.setRecipeContents(resultSet.getString("recipe_contents"));
                dish.setSteakGrades(resultSet.getString("steak_grades"));
                dish.setAccompaniments(resultSet.getString("accompaniments"));
                dish.setInMenu(resultSet.getBoolean("in_menu"));
                dishes.add(dish);
            }
        }
        return dishes;
    }

    private List<MenyOption> findOptions(String sql) throws SQLException {
        List<MenyOption> options = new ArrayList<>();
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                options.add(new MenyOption(resultSet.getInt("id"), resultSet.getString("namn")));
            }
        }
        return options;
    }

    private void rollback(Connection connection, SQLException originalException) {
        try {
            connection.rollback();
        } catch (SQLException rollbackException) {
            originalException.addSuppressed(rollbackException);
        }
    }
}