package miun.se.restaurang.meny;

import jakarta.annotation.PostConstruct;
import jakarta.faces.view.ViewScoped;
import jakarta.inject.Inject;
import jakarta.inject.Named;

import java.io.Serializable;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

@Named("lunchMenyBean")
@ViewScoped
public class LunchMenyBean implements Serializable {
    private static final long serialVersionUID = 1L;
    private static final Logger LOGGER = Logger.getLogger(LunchMenyBean.class.getName());

    @Inject
    MenyDao menyDao;

    private String selectedDate;
    private List<LunchRatt> savedDishes = new ArrayList<>();
    private List<LunchRatt> lunchDishes = new ArrayList<>();
    private String newDishName;
    private Integer newDishPrice;
    private String newDishDescription;
    private boolean dishCreated;
    private String statusMessage = "";

    @PostConstruct
    public void initialize() {
        selectedDate = LocalDate.now().toString();
        reloadLists();
    }

    public void changeDate() {
        LocalDate date = parseSelectedDate();
        if (date == null) {
            statusMessage = "Välj ett giltigt datum.";
            return;
        }
        reloadLists(date);
        statusMessage = "";
    }

    public void prepareNewDish() {
        resetNewDishForm();
        dishCreated = false;
        statusMessage = "";
    }

    public void saveDish() {
        dishCreated = false;
        String validationMessage = validateNewDish();
        if (validationMessage != null) {
            statusMessage = validationMessage;
            return;
        }
        try {
            menyDao.createLunchDish(newDishName.trim(), newDishPrice,
                    newDishDescription == null || newDishDescription.isBlank() ? null : newDishDescription.trim());
            dishCreated = true;
            resetNewDishForm();
            LocalDate date = parseSelectedDate();
            if (date != null) {
                reloadLists(date);
            }
            statusMessage = "Lunchrätten har sparats och visas nu bland sparade rätter.";
        } catch (SQLException exception) {
            reportFailure("Lunchrätten kunde inte sparas. Kontrollera uppgifterna och försök igen.", exception);
        }
    }

    public void addDish(int dishId) {
        LocalDate date = parseSelectedDate();
        if (date == null) {
            statusMessage = "Välj ett giltigt datum.";
            return;
        }
        if (isSelected(dishId)) {
            statusMessage = "Rätten finns redan i lunchutkastet.";
            return;
        }
        try {
            menyDao.addDishToLunch(date, dishId);
            reloadLists(date);
            statusMessage = "Rätten har lagts till i lunchutkastet.";
        } catch (SQLException exception) {
            reportFailure("Kunde inte lägga till rätten i lunchmenyn.", exception);
        }
    }

    public void removeDish(int dishId) {
        LocalDate date = parseSelectedDate();
        if (date == null) {
            statusMessage = "Välj ett giltigt datum.";
            return;
        }
        try {
            menyDao.removeDishFromLunch(date, dishId);
            reloadLists(date);
            statusMessage = "Rätten har tagits bort från lunchutkastet.";
        } catch (SQLException exception) {
            reportFailure("Kunde inte ta bort rätten från lunchmenyn.", exception);
        }
    }

    public void deleteSavedDish(int dishId) {
        try {
            if (!menyDao.deleteLunchDish(dishId)) {
                statusMessage = "Lunchrätten finns inte längre i registret.";
                return;
            }
            reloadLists();
            statusMessage = "Lunchrätten har tagits bort från registret.";
        } catch (SQLException exception) {
            reportFailure("Kunde inte ta bort lunchrätten från registret.", exception);
        }
    }

    public void saveDraft() {
        LocalDate date = parseSelectedDate();
        if (date == null) {
            statusMessage = "Välj ett giltigt datum.";
            return;
        }
        try {
            menyDao.saveLunchDraft(date, lunchDishes.stream().map(LunchRatt::getId).toList());
            reloadLists(date);
            statusMessage = "Lunchutkastet har sparats.";
        } catch (SQLException exception) {
            reportFailure("Kunde inte spara lunchutkastet.", exception);
        }
    }

    public void publishLunch() {
        LocalDate date = parseSelectedDate();
        if (date == null) {
            statusMessage = "Välj ett giltigt datum.";
            return;
        }
        try {
            menyDao.publishLunch(date);
            statusMessage = "Lunchmenyn för " + date + " har publicerats.";
        } catch (SQLException exception) {
            reportFailure("Kunde inte publicera lunchmenyn.", exception);
        }
    }

    public boolean isSelected(int dishId) {
        return lunchDishes.stream().anyMatch(dish -> dish.getId() == dishId);
    }

    public String getSelectedDate() {
        return selectedDate;
    }

    public void setSelectedDate(String selectedDate) {
        this.selectedDate = selectedDate;
    }

    public List<LunchRatt> getSavedDishes() {
        return savedDishes;
    }

    public List<LunchRatt> getLunchDishes() {
        return lunchDishes;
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

    public boolean isDishCreated() {
        return dishCreated;
    }

    public String getStatusMessage() {
        return statusMessage;
    }

    private void reloadLists() {
        LocalDate date = parseSelectedDate();
        if (date != null) {
            reloadLists(date);
        }
    }

    private void reloadLists(LocalDate date) {
        try {
            savedDishes = menyDao.findSavedLunchDishes();
            lunchDishes = menyDao.findLunchDishes(date, false);
        } catch (SQLException exception) {
            reportFailure("Kunde inte läsa lunchmenyn från databasen.", exception);
        }
    }

    private LocalDate parseSelectedDate() {
        try {
            return LocalDate.parse(selectedDate);
        } catch (DateTimeParseException | NullPointerException exception) {
            return null;
        }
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
        return null;
    }

    private void resetNewDishForm() {
        newDishName = "";
        newDishPrice = null;
        newDishDescription = "";
    }

    private void reportFailure(String message, SQLException exception) {
        LOGGER.log(Level.SEVERE, message, exception);
        statusMessage = message;
    }
}