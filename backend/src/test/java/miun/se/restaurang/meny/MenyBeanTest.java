package miun.se.restaurang.meny;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MenyBeanTest {
    @Test
    void menuActionsChangeOnlySelectionAndKeepDishInSavedList() {
        StubMenyDao dao = new StubMenyDao();
        MenyBean bean = beanWith(dao);

        bean.addToMenu(1);
        bean.addToMenu(1);

        assertEquals(2, bean.getSavedDishes().size());
        assertEquals(1, bean.getMenuDishes().size());
        assertTrue(bean.getSavedDishes().get(0).isInMenu());
        assertEquals("Förrätt", bean.getMenuCategories().get(0).getName());

        bean.removeFromMenu(1);

        assertEquals(2, bean.getSavedDishes().size());
        assertTrue(bean.getMenuDishes().isEmpty());
        assertTrue(bean.getMenuCategories().isEmpty());
        assertEquals("Toast Skogen", bean.getSavedDishes().get(0).getName());
        assertEquals(2, dao.allDishes.size());
    }

    @Test
    void createsDishAndRecipeTogetherAndReloadsSavedDishes() {
        StubMenyDao dao = new StubMenyDao();
        MenyBean bean = beanWith(dao);
        bean.prepareNewDish();
        bean.setNewDishName("Ny rätt");
        bean.setNewDishPrice(180);
        bean.setNewDishDescription("En testbeskrivning");
        bean.setNewDishCategoryId(2);
        ReceptIngrediensInput recipeIngredient = new ReceptIngrediensInput();
        recipeIngredient.setIngredientId(10);
        recipeIngredient.setAmountGrams(new java.math.BigDecimal("125.5"));
        bean.getRecipeIngredients().add(recipeIngredient);

        bean.saveDish();

        assertTrue(bean.isDishCreated());
        assertEquals("Ny rätt", dao.createdDish.getName());
        assertEquals(1, dao.createdRecipe.size());
        assertEquals(125.5, dao.createdRecipe.get(0).getAmountGrams().doubleValue());
        assertTrue(bean.getSavedDishes().stream().anyMatch(dish -> dish.getName().equals("Ny rätt")));
    }

    @Test
    void rejectsInvalidDishWithoutWritingToDao() {
        StubMenyDao dao = new StubMenyDao();
        MenyBean bean = beanWith(dao);
        bean.prepareNewDish();
        bean.setNewDishName("Ny rätt");
        bean.setNewDishPrice(180);
        bean.setNewDishCategoryId(2);
        ReceptIngrediensInput recipeIngredient = new ReceptIngrediensInput();
        recipeIngredient.setIngredientId(10);
        recipeIngredient.setAmountGrams(new java.math.BigDecimal("0"));
        bean.getRecipeIngredients().add(recipeIngredient);

        bean.saveDish();

        assertFalse(bean.isDishCreated());
        assertTrue(bean.getStatusMessage().contains("större än 0"));
        assertEquals(0, dao.createDishCalls);
    }

    @Test
    void publicationCopiesCurrentSelectionAndCustomersReadOnlyPublishedDishes() {
        StubMenyDao dao = new StubMenyDao();
        MenyBean bean = beanWith(dao);
        bean.addToMenu(1);
        bean.publishMenu();

        KundMenyBean customerBean = new KundMenyBean();
        customerBean.menyDao = dao;
        customerBean.initialize();

        assertEquals(1, customerBean.getDinnerDishes().size());
        assertEquals("Toast Skogen", customerBean.getDinnerDishes().get(0).getName());
        bean.removeFromMenu(1);
        customerBean.initialize();
        assertEquals(1, customerBean.getDinnerDishes().size());
    }

    private MenyBean beanWith(StubMenyDao dao) {
        MenyBean bean = new MenyBean();
        bean.menyDao = dao;
        bean.initialize();
        return bean;
    }

    private static class StubMenyDao extends MenyDao {
        private final List<MenyRatt> allDishes = new ArrayList<>();
        private final Set<Integer> selectedDishIds = new LinkedHashSet<>();
        private final Set<Integer> publishedDishIds = new LinkedHashSet<>();
        private final List<ReceptIngrediensInput> createdRecipe = new ArrayList<>();
        private MenyRatt createdDish;
        private int createDishCalls;

        private StubMenyDao() {
            allDishes.add(dish(1, "Toast Skogen", "Förrätt"));
            allDishes.add(dish(2, "Svamprisotto", "Varmrätt"));
            allDishes.get(0).setPrice(145);
            allDishes.get(1).setPrice(195);
        }

        @Override
        public List<MenyRatt> findSavedDishes() {
            allDishes.forEach(dish -> dish.setInMenu(selectedDishIds.contains(dish.getId())));
            return new ArrayList<>(allDishes);
        }

        @Override
        public List<MenyRatt> findMenuDishes() {
            List<MenyRatt> selected = new ArrayList<>();
            for (MenyRatt dish : allDishes) {
                if (selectedDishIds.contains(dish.getId())) {
                    selected.add(dish);
                }
            }
            return selected;
        }

        @Override
        public List<MenyRatt> findPublishedDishes() {
            return allDishes.stream()
                    .filter(dish -> publishedDishIds.contains(dish.getId()))
                    .toList();
        }

        @Override
        public List<MenyOption> findCategories() {
            return List.of(new MenyOption(1, "Förrätt"), new MenyOption(2, "Varmrätt"));
        }

        @Override
        public List<MenyOption> findIngredients() {
            return List.of(new MenyOption(10, "Potatis"));
        }

        @Override
        public void addDishToMenu(int dishId) {
            if (allDishes.stream().anyMatch(dish -> dish.getId() == dishId)) {
                selectedDishIds.add(dishId);
            }
        }

        @Override
        public void removeDishFromMenu(int dishId) {
            selectedDishIds.remove(dishId);
        }

        @Override
        public int createDish(String name, int price, String description, Integer categoryId,
                              List<ReceptIngrediensInput> recipeIngredients) {
            createDishCalls++;
            createdDish = dish(allDishes.size() + 1, name,
                    categoryId == 1 ? "Förrätt" : "Varmrätt");
            createdDish.setPrice(price);
            createdDish.setDescription(description);
            allDishes.add(createdDish);
            createdRecipe.clear();
            createdRecipe.addAll(recipeIngredients);
            return createdDish.getId();
        }

        @Override
        public void publishCurrentMenu() {
            publishedDishIds.clear();
            publishedDishIds.addAll(selectedDishIds);
        }

        private static MenyRatt dish(int id, String name, String category) {
            MenyRatt dish = new MenyRatt();
            dish.setId(id);
            dish.setName(name);
            dish.setCategoryName(category);
            return dish;
        }
    }
}