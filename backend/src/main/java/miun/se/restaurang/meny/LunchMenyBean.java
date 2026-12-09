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
    private List<MenyRatt> savedDishes = new ArrayList<>();
    private List<MenyKategori> savedCategories = new ArrayList<>();
    private List<MenyRatt> lunchDishes = new ArrayList<>();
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

    public void refresh() {
        LocalDate date = parseSelectedDate();
        if (date != null) {
            reloadLists(date);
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
        if (lunchDishes.size() >= 3) {
            statusMessage = "Lunchutkastet kan innehålla högst tre rätter.";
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

    public void saveDraft() {
        LocalDate date = parseSelectedDate();
        if (date == null) {
            statusMessage = "Välj ett giltigt datum.";
            return;
        }
        try {
            menyDao.saveLunchDraft(date, lunchDishes.stream().map(MenyRatt::getId).toList());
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
        if (lunchDishes.size() != 3) {
            statusMessage = "Välj exakt tre varmrätter innan lunchmenyn publiceras.";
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

    public List<MenyRatt> getSavedDishes() {
        return savedDishes;
    }

    public List<MenyKategori> getSavedCategories() {
        return savedCategories;
    }

    public List<MenyRatt> getLunchDishes() {
        return lunchDishes;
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
            savedDishes = menyDao.findSavedHotDishes();
            savedCategories = new ArrayList<>();
            if (!savedDishes.isEmpty()) {
                MenyKategori hotDishes = new MenyKategori(savedDishes.get(0).getCategoryName());
                hotDishes.getDishes().addAll(savedDishes);
                savedCategories.add(hotDishes);
            }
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

    private void reportFailure(String message, SQLException exception) {
        LOGGER.log(Level.SEVERE, message, exception);
        statusMessage = message;
    }
}