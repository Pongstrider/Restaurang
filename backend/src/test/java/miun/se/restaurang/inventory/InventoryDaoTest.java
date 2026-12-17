package miun.se.restaurang.inventory;

import org.junit.jupiter.api.Test;

import javax.sql.DataSource;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class InventoryDaoTest {
    @Test
    void createsMissingIngredientAndReusesExistingOneForPurchases() throws Exception {
        FakeDatabase database = new FakeDatabase();
        InventoryDao dao = new InventoryDao();
        Field dataSourceField = InventoryDao.class.getDeclaredField("dataSource");
        dataSourceField.setAccessible(true);
        dataSourceField.set(dao, database.dataSource());

        dao.createPurchase("Oregano", new BigDecimal("25.000"));

        assertEquals(1, database.ingredients.size());
        int ingredientId = database.ingredients.get("Oregano");
        assertEquals(BigDecimal.ZERO, database.inventory.get(ingredientId));
        assertEquals(1, database.purchaseCount);

        database.inventory.put(ingredientId, new BigDecimal("12.500"));
        dao.createPurchase("Oregano", new BigDecimal("10.000"));

        assertEquals(1, database.ingredients.size());
        assertEquals(new BigDecimal("12.500"), database.inventory.get(ingredientId));
        assertEquals(2, database.purchaseCount);
        assertEquals(2, database.commitCount);
    }

    private static class FakeDatabase {
        private final Map<String, Integer> ingredients = new HashMap<>();
        private final Map<Integer, BigDecimal> inventory = new HashMap<>();
        private int nextIngredientId = 1;
        private int lastInsertId;
        private int purchaseCount;
        private int commitCount;

        private DataSource dataSource() {
            return (DataSource) Proxy.newProxyInstance(DataSource.class.getClassLoader(),
                    new Class<?>[]{DataSource.class}, (proxy, method, args) -> {
                        if (method.getName().equals("getConnection")) {
                            return connection();
                        }
                        return defaultValue(method.getReturnType());
                    });
        }

        private Connection connection() {
            return (Connection) Proxy.newProxyInstance(Connection.class.getClassLoader(),
                    new Class<?>[]{Connection.class}, (proxy, method, args) -> {
                        switch (method.getName()) {
                            case "prepareStatement":
                                return statement((String) args[0]);
                            case "commit":
                                commitCount++;
                                return null;
                            case "close":
                            case "rollback":
                            case "setAutoCommit":
                                return null;
                            default:
                                return defaultValue(method.getReturnType());
                        }
                    });
        }

        private PreparedStatement statement(String sql) {
            Map<Integer, Object> parameters = new HashMap<>();
            return (PreparedStatement) Proxy.newProxyInstance(PreparedStatement.class.getClassLoader(),
                    new Class<?>[]{PreparedStatement.class}, (proxy, method, args) -> {
                        switch (method.getName()) {
                            case "setString":
                            case "setInt":
                            case "setBigDecimal":
                                parameters.put((Integer) args[0], args[1]);
                                return null;
                            case "executeUpdate":
                                return executeUpdate(sql, parameters);
                            case "executeQuery":
                                return resultSet(lastInsertId);
                            case "close":
                                return null;
                            default:
                                return defaultValue(method.getReturnType());
                        }
                    });
        }

        private int executeUpdate(String sql, Map<Integer, Object> parameters) throws SQLException {
            if (sql.startsWith("INSERT INTO `Ingrediens`")) {
                String name = (String) parameters.get(1);
                Integer ingredientId = ingredients.get(name);
                if (ingredientId == null) {
                    ingredientId = nextIngredientId++;
                    ingredients.put(name, ingredientId);
                }
                lastInsertId = ingredientId;
                return 1;
            }
            if (sql.startsWith("INSERT INTO `Inventory`")) {
                inventory.putIfAbsent((Integer) parameters.get(1), BigDecimal.ZERO);
                return 1;
            }
            if (sql.startsWith("INSERT INTO `Inköpslista`")) {
                purchaseCount++;
                return 1;
            }
            throw new SQLException("Unexpected SQL: " + sql);
        }

        private ResultSet resultSet(int value) {
            boolean[] hasNext = {true};
            return (ResultSet) Proxy.newProxyInstance(ResultSet.class.getClassLoader(),
                    new Class<?>[]{ResultSet.class}, (proxy, method, args) -> {
                        switch (method.getName()) {
                            case "next":
                                boolean next = hasNext[0];
                                hasNext[0] = false;
                                return next;
                            case "getInt":
                                return value;
                            case "close":
                                return null;
                            default:
                                return defaultValue(method.getReturnType());
                        }
                    });
        }

        private Object defaultValue(Class<?> returnType) {
            if (!returnType.isPrimitive() || returnType == void.class) {
                return null;
            }
            if (returnType == boolean.class) {
                return false;
            }
            if (returnType == char.class) {
                return '\0';
            }
            if (returnType == byte.class) {
                return (byte) 0;
            }
            if (returnType == short.class) {
                return (short) 0;
            }
            if (returnType == int.class) {
                return 0;
            }
            if (returnType == long.class) {
                return 0L;
            }
            if (returnType == float.class) {
                return 0F;
            }
            return 0D;
        }
    }
}