package miun.se.restaurang.meny;

import jakarta.annotation.PostConstruct;
import jakarta.faces.view.ViewScoped;
import jakarta.inject.Inject;
import jakarta.inject.Named;

import java.io.Serializable;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

@Named("menyBean")
@ViewScoped
public class MenyBean implements Serializable {
    private static final long serialVersionUID = 1L;
    private static final Logger LOGGER = Logger.getLogger(MenyBean.class.getName());

    @Inject
    MenyDao menyDao;

    private List<MenyRatt> savedDishes = new ArrayList<>();
    private List<MenyKategori> savedCategories = new ArrayList<>();
    private List<MenyRatt> menuDishes = new ArrayList<>();
    private List<MenyKategori> menuCategories = new ArrayList<>();
    private List<MenyOption> categoryOptions = new ArrayList<>();
    private List<MenyOption> ingredientOptions = new ArrayList<>();
    private String newDishName;
    private Integer newDishPrice;
    private String newDishDescription;
    private Integer newDishCategoryId;
    private List<ReceptIngrediensInput> recipeIngredients = new ArrayList<>();
    private boolean dishCreated;
    private String statusMessage = "";

    @PostConstruct
    public void initialize() {
        try {
            reloadLists();
            reloadFormOptions();
        } catch (SQLException exception) {
            reportFailure("Kunde inte läsa rätterna från databasen.", exception);
        }
    }

    public void addToMenu(int dishId) {
        try {
            menyDao.addDishToMenu(dishId);
            reloadLists();
            statusMessage = "Rätten har lagts till i menyn.";
        } catch (SQLException exception) {
            reportFailure("Kunde inte lägga till rätten i menyn.", exception);
        }
    }

    public void removeFromMenu(int dishId) {
        try {
            menyDao.removeDishFromMenu(dishId);
            reloadLists();
            statusMessage = "Rätten har tagits bort från menyn.";
        } catch (SQLException exception) {
            reportFailure("Kunde inte ta bort rätten från menyn.", exception);
        }
    }

    public void deleteSavedDish(int dishId) {
        try {
            if (!menyDao.deleteDinnerDish(dishId)) {
                statusMessage = "Rätten finns i beställningshistorik och kan därför inte tas bort från registret.";
                return;
            }
            reloadLists();
            statusMessage = "Rätten har tagits bort från registret.";
        } catch (SQLException exception) {
            reportFailure("Kunde inte ta bort rätten från registret.", exception);
        }
    }

    public void prepareNewDish() {
        resetNewDishForm();
        statusMessage = "";
        dishCreated = false;
        try {
            reloadFormOptions();
        } catch (SQLException exception) {
            reportFailure("Kunde inte läsa kategorier och ingredienser.", exception);
        }
    }

    public void addRecipeIngredient() {
        recipeIngredients.add(new ReceptIngrediensInput());
    }

    public void removeRecipeIngredient(int index) {
        if (index >= 0 && index < recipeIngredients.size()) {
            recipeIngredients.remove(index);
        }
    }

    public void confirmRecipeSelection() {
        // The form values are applied to this view-scoped bean by JSF before this action runs.
    }

    public void saveDish() {
        dishCreated = false;
        String validationMessage = validateNewDish();
        if (validationMessage != null) {
            statusMessage = validationMessage;
            return;
        }
        try {
            menyDao.createDish(newDishName.trim(), newDishPrice,
                    newDishDescription == null ? null : newDishDescription.trim(),
                    newDishCategoryId, recipeIngredients);
            dishCreated = true;
            resetNewDishForm();
            statusMessage = "Rätten har sparats och visas nu bland sparade rätter.";
            try {
                reloadLists();
            } catch (SQLException exception) {
                reportFailure("Rätten sparades, men listan kunde inte uppdateras just nu.", exception);
            }
        } catch (SQLException exception) {
            reportFailure("Rätten kunde inte sparas. Kontrollera uppgifterna och försök igen.", exception);
        }
    }

    public void publishMenu() {
        try {
            menyDao.publishCurrentMenu();
            statusMessage = "Menyn har publicerats och visas nu för kunderna.";
        } catch (SQLException exception) {
            reportFailure("Kunde inte publicera menyn.", exception);
        }
    }

    public List<MenyRatt> getSavedDishes() {
        return savedDishes;
    }

    public List<MenyKategori> getSavedCategories() {
        return savedCategories;
    }

    public List<MenyRatt> getMenuDishes() {
        return menuDishes;
    }

    public List<MenyKategori> getMenuCategories() {
        return menuCategories;
    }

    public String getStatusMessage() {
        return statusMessage;
    }

    public List<MenyOption> getCategoryOptions() {
        return categoryOptions;
    }

    public List<MenyOption> getIngredientOptions() {
        return ingredientOptions;
    }

    public String getNewDishName() {
        return newDishName;
    }

    public void setNewDishName(String newDishName) {
        this.newDishName = newDishName;
    }

    public Integer getNewDishPrice() {
        return newDishPrice;
    }

    public void setNewDishPrice(Integer newDishPrice) {
        this.newDishPrice = newDishPrice;
    }

    public String getNewDishDescription() {
        return newDishDescription;
    }

    public void setNewDishDescription(String newDishDescription) {
        this.newDishDescription = newDishDescription;
    }

    public Integer getNewDishCategoryId() {
        return newDishCategoryId;
    }

    public void setNewDishCategoryId(Integer newDishCategoryId) {
        this.newDishCategoryId = newDishCategoryId;
    }

    public List<ReceptIngrediensInput> getRecipeIngredients() {
        return recipeIngredients;
    }

    public String getRecipeSummary() {
        List<String> entries = new ArrayList<>();
        for (ReceptIngrediensInput recipeIngredient : recipeIngredients) {
            if (recipeIngredient.getIngredientId() == null || recipeIngredient.getAmountGrams() == null) {
                continue;
            }
            ingredientOptions.stream()
                    .filter(option -> option.getId() == recipeIngredient.getIngredientId())
                    .findFirst()
                    .ifPresent(option -> entries.add(option.getName() + " · " +
                            recipeIngredient.getAmountGrams().stripTrailingZeros().toPlainString() + " g"));
        }
        return entries.isEmpty() ? "Inga ingredienser valda" : String.join(", ", entries);
    }

    public boolean isDishCreated() {
        return dishCreated;
    }

    private void reloadLists() throws SQLException {
        savedDishes = menyDao.findSavedDishes();
        savedCategories = groupByCategory(savedDishes);
        menuDishes = menyDao.findMenuDishes();
        menuCategories = groupByCategory(menuDishes);
    }

    private void reloadFormOptions() throws SQLException {
        categoryOptions = menyDao.findCategories();
        ingredientOptions = menyDao.findIngredients();
    }

    private String validateNewDish() {
        if (newDishName == null || newDishName.isBlank() || newDishName.trim().length() > 100) {
            return "Ange ett rättsnamn på högst 100 tecken.";
        }
        if (newDishPrice == null || newDishPrice <= 0) {
            return "Ange ett pris som är ett positivt heltal.";
        }
        if (newDishDescription != null && newDishDescription.length() > 255) {
            return "Beskrivningen får vara högst 255 tecken.";
        }
        if (newDishCategoryId == null || categoryOptions.stream()
                .noneMatch(category -> category.getId() == newDishCategoryId)) {
            return "Välj en kategori från listan.";
        }

        Set<Integer> ingredientIds = new HashSet<>();
        for (ReceptIngrediensInput ingredient : recipeIngredients) {
            if (ingredient.getIngredientId() == null || ingredient.getAmountGrams() == null) {
                return "Välj en ingrediens och ange mängd i gram för varje ingrediensrad.";
            }
            BigDecimal amount = ingredient.getAmountGrams();
            if (amount.signum() <= 0 || amount.stripTrailingZeros().scale() > 3) {
                return "Ingrediensmängder måste vara större än 0 gram med högst tre decimaler.";
            }
            if (ingredientOptions.stream().noneMatch(option -> option.getId() == ingredient.getIngredientId())) {
                return "Välj ingredienser från listan.";
            }
            if (!ingredientIds.add(ingredient.getIngredientId())) {
                return "Samma ingrediens kan bara anges en gång per rätt.";
            }
        }
        return null;
    }

    private void resetNewDishForm() {
        newDishName = "";
        newDishPrice = null;
        newDishDescription = "";
        newDishCategoryId = null;
        recipeIngredients = new ArrayList<>();
    }

    private List<MenyKategori> groupByCategory(List<MenyRatt> dishes) {
        Map<String, MenyKategori> categories = new LinkedHashMap<>();
        for (MenyRatt dish : dishes) {
            String categoryName = dish.getCategoryName();
            if (categoryName == null || categoryName.isBlank()) {
                categoryName = "Övrigt";
            }
            categories.computeIfAbsent(categoryName, MenyKategori::new).getDishes().add(dish);
        }
        List<MenyKategori> orderedCategories = new ArrayList<>(categories.values());
        orderedCategories.sort(Comparator.comparing(category ->
                category.getName().equalsIgnoreCase("Dryck") ||
                        category.getName().equalsIgnoreCase("Drycker")));
        return orderedCategories;
    }

    private void reportFailure(String message, SQLException exception) {
        LOGGER.log(Level.SEVERE, message, exception);
        statusMessage = message;
    }
}