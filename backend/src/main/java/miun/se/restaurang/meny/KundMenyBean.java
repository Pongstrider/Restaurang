package miun.se.restaurang.meny;

import jakarta.annotation.PostConstruct;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.inject.Named;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

@Named("kundMenyBean")
@RequestScoped
public class KundMenyBean {
    private static final Logger LOGGER = Logger.getLogger(KundMenyBean.class.getName());

    @Inject
    MenyDao menyDao;

    private List<MenyRatt> publishedDishes = new ArrayList<>();
    private String errorMessage = "";

    @PostConstruct
    public void initialize() {
        try {
            publishedDishes = menyDao.findPublishedDishes();
        } catch (SQLException exception) {
            LOGGER.log(Level.SEVERE, "Kunde inte läsa den publicerade menyn.", exception);
            errorMessage = "Menyn kunde inte hämtas just nu.";
        }
    }

    public List<MenyRatt> getLunchDishes() {
        return publishedDishes.stream()
                .filter(dish -> dish.getCategoryName() != null && dish.getCategoryName().equalsIgnoreCase("Lunch"))
                .toList();
    }

    public List<MenyRatt> getDinnerDishes() {
        return publishedDishes.stream()
                .filter(dish -> dish.getCategoryName() == null || !dish.getCategoryName().equalsIgnoreCase("Lunch"))
                .toList();
    }

    public String getErrorMessage() {
        return errorMessage;
    }
}