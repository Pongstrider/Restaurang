package miun.se.restaurang.meny;

import org.junit.jupiter.api.Test;

import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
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

    @Test
    void groupsDinnerDishesUnderTheirCategoryHeadings() {
        StubMenyDao dao = new StubMenyDao();
        dao.allDishes.add(2, StubMenyDao.dish(3, "Kantarelltoast", "Förrätt"));
        dao.publishedDishIds.addAll(Set.of(1, 2, 3));
        KundMenyBean bean = new KundMenyBean();
        bean.menyDao = dao;

        bean.initialize();

        assertEquals(2, bean.getDinnerCategories().size());
        assertEquals("Förrätt", bean.getDinnerCategories().get(0).getName());
        assertEquals(2, bean.getDinnerCategories().get(0).getDishes().size());
        assertEquals("Toast Skogen", bean.getDinnerCategories().get(0).getDishes().get(0).getName());
        assertEquals("Kantarelltoast", bean.getDinnerCategories().get(0).getDishes().get(1).getName());
        assertEquals("Varmrätt", bean.getDinnerCategories().get(1).getName());
        assertEquals("Svamprisotto", bean.getDinnerCategories().get(1).getDishes().get(0).getName());
    }

    @Test
    void groupsAllSavedDishesUnderTheirCategoryHeadings() {
        StubMenyDao dao = new StubMenyDao();
        dao.allDishes.add(2, StubMenyDao.dish(3, "Kantarelltoast", "Förrätt"));
        MenyBean bean = beanWith(dao);

        assertEquals(2, bean.getSavedCategories().size());
        assertEquals("Förrätt", bean.getSavedCategories().get(0).getName());
        assertEquals(2, bean.getSavedCategories().get(0).getDishes().size());
        assertEquals("Toast Skogen", bean.getSavedCategories().get(0).getDishes().get(0).getName());
        assertEquals("Kantarelltoast", bean.getSavedCategories().get(0).getDishes().get(1).getName());
        assertEquals("Varmrätt", bean.getSavedCategories().get(1).getName());
        assertEquals("Svamprisotto", bean.getSavedCategories().get(1).getDishes().get(0).getName());
    }

    @Test
    void placesDryckCategoryLastOnCustomerAndAdminMenus() {
        StubMenyDao dao = new StubMenyDao();
        dao.allDishes.add(0, StubMenyDao.dish(3, "Alkoholfri öl", "Dryck"));
        dao.publishedDishIds.addAll(Set.of(1, 2, 3));
        MenyBean adminBean = beanWith(dao);
        adminBean.addToMenu(1);
        adminBean.addToMenu(3);

        KundMenyBean customerBean = new KundMenyBean();
        customerBean.menyDao = dao;
        customerBean.initialize();

        assertEquals("Dryck", adminBean.getSavedCategories().get(2).getName());
        assertEquals("Dryck", adminBean.getMenuCategories().get(1).getName());
        assertEquals("Dryck", customerBean.getDinnerCategories().get(2).getName());
    }

    @Test
    void lunchViewShowsOnlyHotDishesAndChangesDoNotAffectDinner() {
        StubMenyDao dao = new StubMenyDao();
        dao.allDishes.add(StubMenyDao.dish(3, "Kantarelltoast", "Förrätt"));
        LunchMenyBean bean = lunchBeanWith(dao);

        assertEquals(List.of("Svamprisotto"), bean.getSavedDishes().stream().map(MenyRatt::getName).toList());
        bean.addDish(2);

        LocalDate date = LocalDate.parse(bean.getSelectedDate());
        assertEquals(Set.of(2), dao.lunchDraftSelections.get(date));
        assertTrue(dao.selectedDishIds.isEmpty());
        bean.removeDish(2);
        assertTrue(dao.lunchDraftSelections.get(date).isEmpty());
        assertTrue(dao.selectedDishIds.isEmpty());
    }

    @Test
    void lunchDraftIsLimitedToThreeAndPublishingRequiresThreeUniqueHotDishes() {
        StubMenyDao dao = new StubMenyDao();
        dao.allDishes.add(StubMenyDao.dish(3, "Kyckling", "Varmrätt"));
        dao.allDishes.add(StubMenyDao.dish(4, "Fisk", "Varmrätt"));
        dao.allDishes.add(StubMenyDao.dish(5, "Glass", "Efterrätt"));
        LunchMenyBean bean = lunchBeanWith(dao);

        bean.publishLunch();
        assertEquals(0, dao.publishLunchCalls);
        assertTrue(bean.getStatusMessage().contains("exakt tre"));

        bean.addDish(2);
        bean.addDish(3);
        bean.addDish(4);
        bean.addDish(2);
        bean.addDish(5);

        LocalDate date = LocalDate.parse(bean.getSelectedDate());
        assertEquals(3, bean.getLunchDishes().size());
        assertEquals(3, dao.lunchDraftSelections.get(date).size());
        bean.publishLunch();

        assertEquals(1, dao.publishLunchCalls);
        assertEquals(Set.of(2, 3, 4), dao.publishedLunchSelections.get(date));
        assertTrue(dao.selectedDishIds.isEmpty());
    }

    @Test
    void savingAndPublishingLunchForOneDateDoesNotChangeOtherDatesOrDinner() {
        StubMenyDao dao = new StubMenyDao();
        dao.allDishes.add(StubMenyDao.dish(3, "Kyckling", "Varmrätt"));
        dao.allDishes.add(StubMenyDao.dish(4, "Fisk", "Varmrätt"));
        LunchMenyBean bean = lunchBeanWith(dao);
        LocalDate firstDate = LocalDate.parse(bean.getSelectedDate());

        bean.addDish(2);
        bean.addDish(3);
        bean.addDish(4);
        bean.saveDraft();
        bean.publishLunch();
        bean.setSelectedDate(firstDate.plusDays(1).toString());
        bean.changeDate();

        assertTrue(bean.getLunchDishes().isEmpty());
        assertEquals(Set.of(2, 3, 4), dao.publishedLunchSelections.get(firstDate));
        assertTrue(dao.selectedDishIds.isEmpty());

        KundMenyBean customerBean = new KundMenyBean();
        customerBean.menyDao = dao;
        customerBean.initialize();
        assertEquals(3, customerBean.getLunchDishes().size());
        assertTrue(customerBean.getDinnerDishes().isEmpty());
    }

    private MenyBean beanWith(StubMenyDao dao) {
        MenyBean bean = new MenyBean();
        bean.menyDao = dao;
        bean.initialize();
        return bean;
    }

    private LunchMenyBean lunchBeanWith(StubMenyDao dao) {
        LunchMenyBean bean = new LunchMenyBean();
        bean.menyDao = dao;
        bean.initialize();
        return bean;
    }

    private static class StubMenyDao extends MenyDao {
        private final List<MenyRatt> allDishes = new ArrayList<>();
        private final Set<Integer> selectedDishIds = new LinkedHashSet<>();
        private final Set<Integer> publishedDishIds = new LinkedHashSet<>();
        private final Map<LocalDate, Set<Integer>> lunchDraftSelections = new HashMap<>();
        private final Map<LocalDate, Set<Integer>> publishedLunchSelections = new HashMap<>();
        private final List<ReceptIngrediensInput> createdRecipe = new ArrayList<>();
        private MenyRatt createdDish;
        private int createDishCalls;
        private int publishLunchCalls;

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
        public List<MenyRatt> findSavedHotDishes() {
            return allDishes.stream()
                    .filter(dish -> dish.getCategoryName().equalsIgnoreCase("Varmrätt") ||
                            dish.getCategoryName().equalsIgnoreCase("Varmrätter"))
                    .toList();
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
        public List<MenyRatt> findLunchDishes(LocalDate date, boolean published) {
            Map<LocalDate, Set<Integer>> selections = published ? publishedLunchSelections : lunchDraftSelections;
            return allDishes.stream()
                    .filter(dish -> selections.getOrDefault(date, Set.of()).contains(dish.getId()))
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
        public void addDishToLunch(LocalDate date, int dishId) throws SQLException {
            MenyRatt dish = allDishes.stream().filter(item -> item.getId() == dishId).findFirst().orElse(null);
            if (dish == null || !dish.getCategoryName().equalsIgnoreCase("Varmrätt")) {
                throw new SQLException("Lunchmenyn får endast innehålla varmrätter.");
            }
            Set<Integer> selections = lunchDraftSelections.computeIfAbsent(date, ignored -> new LinkedHashSet<>());
            if (selections.size() >= 3 && !selections.contains(dishId)) {
                throw new SQLException("Lunchutkastet kan innehålla högst tre rätter.");
            }
            selections.add(dishId);
        }

        @Override
        public void removeDishFromLunch(LocalDate date, int dishId) {
            lunchDraftSelections.computeIfAbsent(date, ignored -> new LinkedHashSet<>()).remove(dishId);
        }

        @Override
        public void saveLunchDraft(LocalDate date, List<Integer> dishIds) {
            lunchDraftSelections.put(date, new LinkedHashSet<>(dishIds));
        }

        @Override
        public void publishLunch(LocalDate date) throws SQLException {
            Set<Integer> draft = lunchDraftSelections.getOrDefault(date, Set.of());
            if (draft.size() != 3) {
                throw new SQLException("Välj exakt tre varmrätter innan lunchmenyn publiceras.");
            }
            publishedLunchSelections.put(date, new LinkedHashSet<>(draft));
            publishLunchCalls++;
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