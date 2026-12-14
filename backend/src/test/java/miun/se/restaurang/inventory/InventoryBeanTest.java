package miun.se.restaurang.inventory;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InventoryBeanTest {
    @Test
    void completesPendingPurchasesAndReloadsTheActiveList() {
        StubInventoryDao dao = new StubInventoryDao();
        dao.purchases.add(new ShoppingItem());
        dao.purchases.add(new ShoppingItem());
        InventoryBean bean = beanWith(dao);

        bean.completeShopping();

        assertTrue(bean.getShoppingList().isEmpty());
        assertEquals("2 inköp har genomförts och lagret har uppdaterats.", bean.getStatusMessage());
    }

    @Test
    void resettingUsageLeavesInventoryUnchanged() {
        StubInventoryDao dao = new StubInventoryDao();
        InventoryBean bean = beanWith(dao);
        BigDecimal stockBeforeReset = bean.getInventoryList().get(0).getAmount();

        bean.resetUsage();

        assertEquals(1, dao.resetCalls);
        assertEquals(stockBeforeReset, bean.getInventoryList().get(0).getAmount());
        assertEquals(BigDecimal.ZERO, bean.getUsedIngredients().get(0).getAmount());
    }

    @Test
    void rejectsZeroGramPurchaseBeforeCallingDao() {
        StubInventoryDao dao = new StubInventoryDao();
        InventoryBean bean = beanWith(dao);
        bean.setDialogIngredientName("Kaffe");
        bean.setDialogPurchaseAmount(BigDecimal.ZERO);

        bean.addPurchaseFromDialog();

        assertEquals(0, dao.createPurchaseCalls);
        assertTrue(bean.getStatusMessage().contains("större än 0 gram"));
    }

    @Test
    void deletesUnusedIngredientFromTheRegistry() {
        StubInventoryDao dao = new StubInventoryDao();
        InventoryBean bean = beanWith(dao);

        bean.deleteIngredient(bean.getInventoryList().get(0));

        assertTrue(bean.getInventoryList().isEmpty());
        assertEquals("Ingrediensen har tagits bort från registret.", bean.getStatusMessage());
        assertEquals(1, dao.deleteIngredientCalls);
    }

    @Test
    void keepsIngredientThatCannotBeSafelyRemoved() {
        StubInventoryDao dao = new StubInventoryDao();
        dao.allowIngredientDeletion = false;
        InventoryBean bean = beanWith(dao);

        bean.deleteIngredient(bean.getInventoryList().get(0));

        assertFalse(bean.getInventoryList().isEmpty());
        assertTrue(bean.getStatusMessage().contains("används i ett recept"));
    }

    private InventoryBean beanWith(StubInventoryDao dao) {
        InventoryBean bean = new InventoryBean();
        bean.inventoryDao = dao;
        bean.initialize();
        return bean;
    }

    private static class StubInventoryDao extends InventoryDao {
        private final List<InventoryItem> stock = new ArrayList<>();
        private final List<ShoppingItem> purchases = new ArrayList<>();
        private final List<UsedIngredientItem> used = new ArrayList<>();
        private int resetCalls;
        private int createPurchaseCalls;
        private int deleteIngredientCalls;
        private boolean allowIngredientDeletion = true;

        private StubInventoryDao() {
            InventoryItem inventoryItem = new InventoryItem();
            inventoryItem.setIngredientId(1);
            inventoryItem.setName("Kaffe");
            inventoryItem.setAmount(new BigDecimal("125.500"));
            stock.add(inventoryItem);

            UsedIngredientItem usedItem = new UsedIngredientItem();
            usedItem.setName("Kaffe");
            usedItem.setAmount(new BigDecimal("20.000"));
            usedItem.setLastReset(LocalDateTime.now().minusDays(1));
            used.add(usedItem);
        }

        @Override
        public List<InventoryItem> findInventory() {
            return new ArrayList<>(stock);
        }

        @Override
        public List<ShoppingItem> findActivePurchases() {
            return new ArrayList<>(purchases);
        }

        @Override
        public List<UsedIngredientItem> findUsedIngredients() {
            return new ArrayList<>(used);
        }

        @Override
        public int completePendingPurchases() {
            int completed = purchases.size();
            purchases.clear();
            return completed;
        }

        @Override
        public void resetUsageStatistics() {
            resetCalls++;
            used.forEach(item -> item.setAmount(BigDecimal.ZERO));
        }

        @Override
        public void createPurchase(String ingredientName, BigDecimal amount) throws SQLException {
            createPurchaseCalls++;
        }

        @Override
        public boolean deleteIngredient(int ingredientId) {
            deleteIngredientCalls++;
            if (!allowIngredientDeletion) {
                return false;
            }
            String name = stock.stream()
                    .filter(item -> item.getIngredientId() == ingredientId)
                    .map(InventoryItem::getName)
                    .findFirst()
                    .orElse(null);
            stock.removeIf(item -> item.getIngredientId() == ingredientId);
            if (name != null) {
                purchases.removeIf(item -> item.getName().equals(name));
                used.removeIf(item -> item.getName().equals(name));
            }
            return name != null;
        }
    }
}