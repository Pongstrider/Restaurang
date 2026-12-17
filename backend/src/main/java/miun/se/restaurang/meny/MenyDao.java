package miun.se.restaurang.meny;

import jakarta.annotation.Resource;
import jakarta.enterprise.context.ApplicationScoped;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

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

    public List<LunchRatt> findSavedLunchDishes() throws SQLException {
        String sql = "SELECT id, namn, pris, beskrivning FROM lunch_ratter ORDER BY namn, id";
        return loadLunchDishDetails(sql);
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

    public List<LunchRatt> findLunchDishes(LocalDate date, boolean published) throws SQLException {
        String sql = "SELECT r.id, r.namn, r.pris, r.beskrivning FROM lunch_ratter r " +
                "JOIN lunch_menyval lm ON lm.lunch_ratt_id = r.id " +
                "WHERE lm.lunch_datum = ? AND lm.publicerad = ? ORDER BY r.namn, r.id";
        return loadLunchDishes(sql, date, published);
    }

    public Map<LocalDate, List<LunchRatt>> findPublishedLunchDishes(LocalDate firstDate, LocalDate lastDate)
            throws SQLException {
        String sql = "SELECT lm.lunch_datum, r.id, r.namn, r.pris, r.beskrivning " +
                "FROM lunch_ratter r JOIN lunch_menyval lm ON lm.lunch_ratt_id = r.id " +
                "WHERE lm.lunch_datum BETWEEN ? AND ? AND lm.publicerad = 1 " +
                "ORDER BY lm.lunch_datum, r.namn, r.id";
        Map<LocalDate, List<LunchRatt>> dishesByDate = new LinkedHashMap<>();
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setDate(1, java.sql.Date.valueOf(firstDate));
            statement.setDate(2, java.sql.Date.valueOf(lastDate));
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    LocalDate date = resultSet.getDate("lunch_datum").toLocalDate();
                    LunchRatt dish = new LunchRatt();
                    dish.setId(resultSet.getInt("id"));
                    dish.setName(resultSet.getString("namn"));
                    dish.setPrice(resultSet.getInt("pris"));
                    dish.setDescription(resultSet.getString("beskrivning"));
                    dishesByDate.computeIfAbsent(date, ignored -> new ArrayList<>()).add(dish);
                }
            }
        }
        return dishesByDate;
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

    public boolean deleteDinnerDish(int dishId) throws SQLException {
        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);
            try {
                if (hasDishReference(connection,
                        "SELECT 1 FROM bestallningsrader WHERE ratt_id = ? LIMIT 1", dishId)) {
                    connection.rollback();
                    return false;
                }
                deleteDishReference(connection, "DELETE FROM menyval WHERE ratt_id = ?", dishId);
                deleteDishReference(connection, "DELETE FROM publicerad_menyval WHERE ratt_id = ?", dishId);
                deleteDishReference(connection, "DELETE FROM recept_ingredienser WHERE ratt_id = ?", dishId);
                deleteDishReference(connection, "DELETE FROM ratt_stekgrader WHERE ratt_id = ?", dishId);
                deleteDishReference(connection, "DELETE FROM ratt_tillbehor WHERE ratt_id = ?", dishId);
                deleteDishReference(connection, "DELETE FROM servitrismeny_import WHERE ratt_id = ?", dishId);
                boolean deleted = deleteDishReference(connection,
                        "DELETE FROM meny_ratter WHERE id = ?", dishId) == 1;
                connection.commit();
                return deleted;
            } catch (SQLException exception) {
                rollback(connection, exception);
                throw exception;
            }
        }
    }

    public boolean deleteLunchDish(int dishId) throws SQLException {
        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);
            try {
                deleteDishReference(connection, "DELETE FROM lunch_menyval WHERE lunch_ratt_id = ?", dishId);
                boolean deleted = deleteDishReference(connection,
                        "DELETE FROM lunch_ratter WHERE id = ?", dishId) == 1;
                connection.commit();
                return deleted;
            } catch (SQLException exception) {
                rollback(connection, exception);
                throw exception;
            }
        }
    }

    private boolean hasDishReference(Connection connection, String sql, int dishId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, dishId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next();
            }
        }
    }

    private int deleteDishReference(Connection connection, String sql, int dishId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, dishId);
            return statement.executeUpdate();
        }
    }

    public void addDishToLunch(LocalDate date, int dishId) throws SQLException {
        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);
            try {
                lockLunchDate(connection, date);
                if (!isLunchDish(connection, dishId)) {
                    throw new SQLException("Rätten finns inte bland sparade lunchrätter.");
                }
                if (containsLunchDish(connection, date, false, dishId)) {
                    connection.commit();
                    return;
                }
                insertLunchDish(connection, date, false, dishId);
                connection.commit();
            } catch (SQLException exception) {
                rollback(connection, exception);
                throw exception;
            }
        }
    }

    public void removeDishFromLunch(LocalDate date, int dishId) throws SQLException {
        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);
            try {
                lockLunchDate(connection, date);
                try (PreparedStatement statement = connection.prepareStatement(
                        "DELETE FROM lunch_menyval WHERE lunch_datum = ? AND publicerad = 0 AND lunch_ratt_id = ?")) {
                    statement.setDate(1, java.sql.Date.valueOf(date));
                    statement.setInt(2, dishId);
                    statement.executeUpdate();
                }
                connection.commit();
            } catch (SQLException exception) {
                rollback(connection, exception);
                throw exception;
            }
        }
    }

    public void saveLunchDraft(LocalDate date, List<Integer> dishIds) throws SQLException {
        if (dishIds.stream().distinct().count() != dishIds.size()) {
            throw new SQLException("Lunchutkastet får inte innehålla samma rätt flera gånger.");
        }
        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);
            try {
                lockLunchDate(connection, date);
                for (Integer dishId : dishIds) {
                    if (dishId == null || !isLunchDish(connection, dishId)) {
                        throw new SQLException("Rätten finns inte bland sparade lunchrätter.");
                    }
                }
                try (PreparedStatement delete = connection.prepareStatement(
                        "DELETE FROM lunch_menyval WHERE lunch_datum = ? AND publicerad = 0")) {
                    delete.setDate(1, java.sql.Date.valueOf(date));
                    delete.executeUpdate();
                }
                for (Integer dishId : dishIds) {
                    insertLunchDish(connection, date, false, dishId);
                }
                connection.commit();
            } catch (SQLException exception) {
                rollback(connection, exception);
                throw exception;
            }
        }
    }

    public void publishLunch(LocalDate date) throws SQLException {
        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);
            try {
                lockLunchDate(connection, date);
                try (PreparedStatement delete = connection.prepareStatement(
                        "DELETE FROM lunch_menyval WHERE lunch_datum = ? AND publicerad = 1")) {
                    delete.setDate(1, java.sql.Date.valueOf(date));
                    delete.executeUpdate();
                }
                try (PreparedStatement insert = connection.prepareStatement(
                        "INSERT INTO lunch_menyval (lunch_datum, lunch_ratt_id, publicerad) " +
                                "SELECT lunch_datum, lunch_ratt_id, 1 FROM lunch_menyval " +
                                "WHERE lunch_datum = ? AND publicerad = 0")) {
                    insert.setDate(1, java.sql.Date.valueOf(date));
                    insert.executeUpdate();
                }
                connection.commit();
            } catch (SQLException exception) {
                rollback(connection, exception);
                throw exception;
            }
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

    public int createLunchDish(String name, int price, String description) throws SQLException {
        String sql = "INSERT INTO lunch_ratter (namn, pris, beskrivning) VALUES (?, ?, ?)";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql, PreparedStatement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, name);
            statement.setInt(2, price);
            if (description == null || description.isBlank()) {
                statement.setNull(3, java.sql.Types.VARCHAR);
            } else {
                statement.setString(3, description);
            }
            if (statement.executeUpdate() != 1) {
                throw new SQLException("The lunch dish could not be inserted.");
            }
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("The database did not return the new lunch dish ID.");
                }
                return keys.getInt(1);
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

    private List<LunchRatt> loadLunchDishes(String sql, LocalDate date, boolean published) throws SQLException {
        List<LunchRatt> dishes = new ArrayList<>();
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setDate(1, java.sql.Date.valueOf(date));
            statement.setBoolean(2, published);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    LunchRatt dish = new LunchRatt();
                    dish.setId(resultSet.getInt("id"));
                    dish.setName(resultSet.getString("namn"));
                    dish.setPrice(resultSet.getInt("pris"));
                    dish.setDescription(resultSet.getString("beskrivning"));
                    dishes.add(dish);
                }
            }
        }
        return dishes;
    }

    private List<LunchRatt> loadLunchDishDetails(String sql) throws SQLException {
        List<LunchRatt> dishes = new ArrayList<>();
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                LunchRatt dish = new LunchRatt();
                dish.setId(resultSet.getInt("id"));
                dish.setName(resultSet.getString("namn"));
                dish.setPrice(resultSet.getInt("pris"));
                dish.setDescription(resultSet.getString("beskrivning"));
                dishes.add(dish);
            }
        }
        return dishes;
    }

    private void lockLunchDate(Connection connection, LocalDate date) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT lunch_ratt_id FROM lunch_menyval WHERE lunch_datum = ? FOR UPDATE")) {
            statement.setDate(1, java.sql.Date.valueOf(date));
            try (ResultSet ignored = statement.executeQuery()) {
                while (ignored.next()) {
                    // Read all matching rows to lock this date's lunch selections.
                }
            }
        }
    }

    private boolean isLunchDish(Connection connection, int dishId) throws SQLException {
        String sql = "SELECT 1 FROM lunch_ratter WHERE id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, dishId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next();
            }
        }
    }

    private boolean containsLunchDish(Connection connection, LocalDate date, boolean published, int dishId)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT 1 FROM lunch_menyval WHERE lunch_datum = ? AND publicerad = ? AND lunch_ratt_id = ?")) {
            statement.setDate(1, java.sql.Date.valueOf(date));
            statement.setBoolean(2, published);
            statement.setInt(3, dishId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next();
            }
        }
    }

    private int countLunchDishes(Connection connection, LocalDate date, boolean published) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT COUNT(*) FROM lunch_menyval WHERE lunch_datum = ? AND publicerad = ?")) {
            statement.setDate(1, java.sql.Date.valueOf(date));
            statement.setBoolean(2, published);
            try (ResultSet resultSet = statement.executeQuery()) {
                resultSet.next();
                return resultSet.getInt(1);
            }
        }
    }

    private List<Integer> findLunchDishIds(Connection connection, LocalDate date, boolean published)
            throws SQLException {
        List<Integer> ids = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT lunch_ratt_id FROM lunch_menyval WHERE lunch_datum = ? AND publicerad = ? FOR UPDATE")) {
            statement.setDate(1, java.sql.Date.valueOf(date));
            statement.setBoolean(2, published);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    ids.add(resultSet.getInt(1));
                }
            }
        }
        return ids;
    }

    private void insertLunchDish(Connection connection, LocalDate date, boolean published, int dishId)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO lunch_menyval (lunch_datum, lunch_ratt_id, publicerad) VALUES (?, ?, ?)")) {
            statement.setDate(1, java.sql.Date.valueOf(date));
            statement.setInt(2, dishId);
            statement.setBoolean(3, published);
            statement.executeUpdate();
        }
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