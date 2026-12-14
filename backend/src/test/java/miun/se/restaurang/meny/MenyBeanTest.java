package miun.se.restaurang.meny;

import org.junit.jupiter.api.Test;

import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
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
    void deletesDinnerDishFromRegistryAndCurrentMenu() {
        StubMenyDao dao = new StubMenyDao();
        MenyBean bean = beanWith(dao);
        bean.addToMenu(1);

        bean.deleteSavedDish(1);

        assertEquals(1, bean.getSavedDishes().size());
        assertTrue(bean.getMenuDishes().isEmpty());
        assertEquals("Rätten har tagits bort från registret.", bean.getStatusMessage());
    }

    @Test
    void doesNotDeleteDinnerDishWithOrderHistory() {
        StubMenyDao dao = new StubMenyDao();
        dao.allowDinnerDishDeletion = false;
        MenyBean bean = beanWith(dao);

        bean.deleteSavedDish(1);

        assertEquals(2, bean.getSavedDishes().size());
        assertTrue(bean.getStatusMessage().contains("beställningshistorik"));
    }

    @Test
    void deletesLunchDishFromRegistryAndLunchSelection() {
        StubMenyDao dao = new StubMenyDao();
        LunchMenyBean bean = lunchBeanWith(dao);
        bean.addDish(101);

        bean.deleteSavedDish(101);

        assertEquals(3, bean.getSavedDishes().size());
        assertTrue(bean.getLunchDishes().isEmpty());
        assertEquals("Lunchrätten har tagits bort från registret.", bean.getStatusMessage());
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
    void customerLunchMenuShowsTodayThroughFridayGroupedOnlyByDay() {
        LocalDate wednesday = LocalDate.of(2026, 12, 16);
        StubMenyDao dao = new StubMenyDao();
        dao.publishedLunchSelections.put(wednesday.minusDays(1), Set.of(101));
        dao.publishedLunchSelections.put(wednesday, Set.of(101));
        dao.publishedLunchSelections.put(wednesday.plusDays(1), Set.of());
        dao.publishedLunchSelections.put(wednesday.plusDays(2), Set.of(103));
        dao.publishedLunchSelections.put(wednesday.plusDays(5), Set.of(102));
        KundMenyBean bean = new KundMenyBean();
        bean.menyDao = dao;

        bean.initialize(wednesday);

        assertEquals(wednesday, dao.requestedLunchStart);
        assertEquals(wednesday.plusDays(2), dao.requestedLunchEnd);
        assertEquals(List.of("Onsdag", "Fredag"),
                bean.getLunchDays().stream().map(LunchMenyDag::getName).toList());
        assertEquals(List.of("Dagens svamprisotto"), bean.getLunchDays().get(0).getDishes()
                .stream().map(LunchRatt::getName).toList());
        assertEquals(List.of("Fisk"), bean.getLunchDays().get(1).getDishes()
                .stream().map(LunchRatt::getName).toList());
    }

    @Test
    void customerLunchMenuOnWeekendStartsWithNextMonday() {
        LocalDate saturday = LocalDate.of(2026, 12, 19);
        StubMenyDao dao = new StubMenyDao();
        KundMenyBean bean = new KundMenyBean();
        bean.menyDao = dao;

        bean.initialize(saturday);

        assertEquals(saturday.plusDays(2), dao.requestedLunchStart);
        assertEquals(saturday.plusDays(6), dao.requestedLunchEnd);
        assertTrue(bean.getLunchDays().isEmpty());
    }

    @Test
    void customerLunchMenuIncludesTodayBeforeTwoAndExcludesItAtTwo() {
        LocalDate monday = LocalDate.of(2026, 12, 14);
        StubMenyDao beforeCutoffDao = new StubMenyDao();
        KundMenyBean beforeCutoffBean = new KundMenyBean();
        beforeCutoffBean.menyDao = beforeCutoffDao;
        beforeCutoffBean.initialize(LocalDateTime.of(monday, LocalTime.of(13, 59)));

        assertEquals(monday, beforeCutoffDao.requestedLunchStart);
        assertEquals(monday.plusDays(4), beforeCutoffDao.requestedLunchEnd);

        StubMenyDao afterCutoffDao = new StubMenyDao();
        KundMenyBean afterCutoffBean = new KundMenyBean();
        afterCutoffBean.menyDao = afterCutoffDao;
        afterCutoffBean.initialize(LocalDateTime.of(monday, LocalTime.of(14, 0)));

        assertEquals(monday.plusDays(1), afterCutoffDao.requestedLunchStart);
        assertEquals(monday.plusDays(4), afterCutoffDao.requestedLunchEnd);
    }

    @Test
    void customerLunchMenuIsEmptyAfterFridayLunchHasEnded() {
        LocalDate friday = LocalDate.of(2026, 12, 18);
        StubMenyDao dao = new StubMenyDao();
        KundMenyBean bean = new KundMenyBean();
        bean.menyDao = dao;

        bean.initialize(LocalDateTime.of(friday, LocalTime.of(14, 0)));

        assertTrue(bean.getLunchDays().isEmpty());
        assertEquals(null, dao.requestedLunchStart);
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
    void lunchViewUsesSeparateDishesAndChangesDoNotAffectDinner() {
        StubMenyDao dao = new StubMenyDao();
        dao.allDishes.add(StubMenyDao.dish(3, "Kantarelltoast", "Förrätt"));
        LunchMenyBean bean = lunchBeanWith(dao);

        assertEquals(List.of("Dagens svamprisotto", "Kyckling", "Fisk", "Glass"),
                bean.getSavedDishes().stream().map(LunchRatt::getName).toList());
        bean.addDish(101);

        LocalDate date = LocalDate.parse(bean.getSelectedDate());
        assertEquals(Set.of(101), dao.lunchDraftSelections.get(date));
        assertTrue(dao.selectedDishIds.isEmpty());
        bean.removeDish(101);
        assertTrue(dao.lunchDraftSelections.get(date).isEmpty());
        assertTrue(dao.selectedDishIds.isEmpty());
    }

    @Test
    void createsLunchDishWithoutAddingItToDinnerMenu() {
        StubMenyDao dao = new StubMenyDao();
        LunchMenyBean bean = lunchBeanWith(dao);
        bean.prepareNewDish();
        bean.setNewDishName("Linsgryta");
        bean.setNewDishPrice(165);
        bean.setNewDishDescription("Serveras med bröd");

        bean.saveDish();

        assertTrue(bean.isDishCreated());
        assertEquals("Linsgryta", dao.createdLunchDish.getName());
        assertEquals(165, dao.createdLunchDish.getPrice());
        assertEquals(2, dao.allDishes.size());
        assertTrue(bean.getSavedDishes().stream().anyMatch(dish -> dish.getName().equals("Linsgryta")));
    }

    @Test
    void lunchDraftAllowsAnyNumberOfUniqueDishesAndPublishingAllowsNone() {
        StubMenyDao dao = new StubMenyDao();
        LunchMenyBean bean = lunchBeanWith(dao);

        bean.publishLunch();
        assertEquals(1, dao.publishLunchCalls);
        assertTrue(dao.publishedLunchSelections.get(LocalDate.parse(bean.getSelectedDate())).isEmpty());

        bean.addDish(101);
        bean.addDish(102);
        bean.addDish(103);
        bean.addDish(104);
        bean.addDish(101);

        LocalDate date = LocalDate.parse(bean.getSelectedDate());
        assertEquals(4, bean.getLunchDishes().size());
        assertEquals(4, dao.lunchDraftSelections.get(date).size());
        bean.publishLunch();

        assertEquals(2, dao.publishLunchCalls);
        assertEquals(Set.of(101, 102, 103, 104), dao.publishedLunchSelections.get(date));
        assertTrue(dao.selectedDishIds.isEmpty());
    }

    @Test
    void savingAndPublishingLunchForOneDateDoesNotChangeOtherDatesOrDinner() {
        StubMenyDao dao = new StubMenyDao();
        LunchMenyBean bean = lunchBeanWith(dao);
        LocalDate firstDate = LocalDate.parse(bean.getSelectedDate());

        bean.addDish(101);
        bean.addDish(102);
        bean.addDish(103);
        bean.saveDraft();
        bean.publishLunch();
        bean.setSelectedDate(firstDate.plusDays(1).toString());
        bean.changeDate();

        assertTrue(bean.getLunchDishes().isEmpty());
        assertEquals(Set.of(101, 102, 103), dao.publishedLunchSelections.get(firstDate));
        assertTrue(dao.selectedDishIds.isEmpty());

        KundMenyBean customerBean = new KundMenyBean();
        customerBean.menyDao = dao;
        customerBean.initialize(LocalDateTime.of(firstDate, LocalTime.of(13, 0)));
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
        private final List<LunchRatt> lunchDishes = new ArrayList<>();
        private final Set<Integer> selectedDishIds = new LinkedHashSet<>();
        private final Set<Integer> publishedDishIds = new LinkedHashSet<>();
        private final Map<LocalDate, Set<Integer>> lunchDraftSelections = new HashMap<>();
        private final Map<LocalDate, Set<Integer>> publishedLunchSelections = new HashMap<>();
        private LocalDate requestedLunchStart;
        private LocalDate requestedLunchEnd;
        private final List<ReceptIngrediensInput> createdRecipe = new ArrayList<>();
        private MenyRatt createdDish;
        private LunchRatt createdLunchDish;
        private int createDishCalls;
        private int publishLunchCalls;
        private boolean allowDinnerDishDeletion = true;

        private StubMenyDao() {
            allDishes.add(dish(1, "Toast Skogen", "Förrätt"));
            allDishes.add(dish(2, "Svamprisotto", "Varmrätt"));
            allDishes.get(0).setPrice(145);
            allDishes.get(1).setPrice(195);
            lunchDishes.add(lunchDish(101, "Dagens svamprisotto"));
            lunchDishes.add(lunchDish(102, "Kyckling"));
            lunchDishes.add(lunchDish(103, "Fisk"));
            lunchDishes.add(lunchDish(104, "Glass"));
        }

        @Override
        public List<MenyRatt> findSavedDishes() {
            allDishes.forEach(dish -> dish.setInMenu(selectedDishIds.contains(dish.getId())));
            return new ArrayList<>(allDishes);
        }

        @Override
        public List<LunchRatt> findSavedLunchDishes() {
            return new ArrayList<>(lunchDishes);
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
        public List<LunchRatt> findLunchDishes(LocalDate date, boolean published) {
            Map<LocalDate, Set<Integer>> selections = published ? publishedLunchSelections : lunchDraftSelections;
            return lunchDishes.stream()
                    .filter(dish -> selections.getOrDefault(date, Set.of()).contains(dish.getId()))
                    .toList();
        }

        @Override
        public Map<LocalDate, List<LunchRatt>> findPublishedLunchDishes(LocalDate firstDate, LocalDate lastDate) {
            requestedLunchStart = firstDate;
            requestedLunchEnd = lastDate;
            Map<LocalDate, List<LunchRatt>> dishesByDate = new HashMap<>();
            for (LocalDate date = firstDate; !date.isAfter(lastDate); date = date.plusDays(1)) {
                Set<Integer> selected = publishedLunchSelections.getOrDefault(date, Set.of());
                List<LunchRatt> dishes = lunchDishes.stream()
                        .filter(dish -> selected.contains(dish.getId()))
                        .toList();
                if (!dishes.isEmpty()) {
                    dishesByDate.put(date, dishes);
                }
            }
            return dishesByDate;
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
        public boolean deleteDinnerDish(int dishId) {
            if (!allowDinnerDishDeletion) {
                return false;
            }
            boolean removed = allDishes.removeIf(dish -> dish.getId() == dishId);
            selectedDishIds.remove(dishId);
            publishedDishIds.remove(dishId);
            return removed;
        }

        @Override
        public boolean deleteLunchDish(int dishId) {
            boolean removed = lunchDishes.removeIf(dish -> dish.getId() == dishId);
            lunchDraftSelections.values().forEach(ids -> ids.remove(dishId));
            publishedLunchSelections.values().forEach(ids -> ids.remove(dishId));
            return removed;
        }

        @Override
        public void addDishToLunch(LocalDate date, int dishId) throws SQLException {
            boolean lunchDish = lunchDishes.stream().anyMatch(dish -> dish.getId() == dishId);
            if (!lunchDish) {
                throw new SQLException("Rätten finns inte bland sparade lunchrätter.");
            }
            Set<Integer> selections = lunchDraftSelections.computeIfAbsent(date, ignored -> new LinkedHashSet<>());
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
        public int createLunchDish(String name, int price, String description) {
            createdLunchDish = lunchDish(lunchDishes.size() + 101, name);
            createdLunchDish.setPrice(price);
            createdLunchDish.setDescription(description);
            lunchDishes.add(createdLunchDish);
            return createdLunchDish.getId();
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

        private static LunchRatt lunchDish(int id, String name) {
            LunchRatt dish = new LunchRatt();
            dish.setId(id);
            dish.setName(name);
            dish.setPrice(150);
            return dish;
        }
    }
}