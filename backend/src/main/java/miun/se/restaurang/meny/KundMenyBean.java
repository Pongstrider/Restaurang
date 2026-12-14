package miun.se.restaurang.meny;

import jakarta.annotation.PostConstruct;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.inject.Named;

import java.sql.SQLException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.TextStyle;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

@Named("kundMenyBean")
@RequestScoped
public class KundMenyBean {
    private static final Logger LOGGER = Logger.getLogger(KundMenyBean.class.getName());
    private static final Locale SWEDISH = Locale.forLanguageTag("sv-SE");

    @Inject
    MenyDao menyDao;

    private List<MenyRatt> publishedDishes = new ArrayList<>();
    private List<LunchMenyDag> publishedLunchDays = new ArrayList<>();
    private String errorMessage = "";

    @PostConstruct
    public void initialize() {
        initialize(LocalDateTime.now());
    }

    void initialize(LocalDate today) {
        initialize(LocalDateTime.of(today, LocalTime.NOON));
    }

    void initialize(LocalDateTime now) {
        errorMessage = "";
        try {
            publishedDishes = menyDao.findPublishedDishes();
            LocalDate today = now.toLocalDate();
            LocalDate firstDate = firstLunchDate(today, now.toLocalTime());
            LocalDate lastDate = today.with(TemporalAdjusters.nextOrSame(DayOfWeek.FRIDAY));
            if (today.getDayOfWeek() == DayOfWeek.SATURDAY || today.getDayOfWeek() == DayOfWeek.SUNDAY) {
                lastDate = firstDate.with(TemporalAdjusters.nextOrSame(DayOfWeek.FRIDAY));
            }
            if (firstDate.isAfter(lastDate)) {
                publishedLunchDays = new ArrayList<>();
            } else {
                Map<LocalDate, List<LunchRatt>> dishesByDate =
                        menyDao.findPublishedLunchDishes(firstDate, lastDate);
                publishedLunchDays = buildLunchDays(firstDate, lastDate, dishesByDate);
            }
        } catch (SQLException exception) {
            LOGGER.log(Level.SEVERE, "Kunde inte läsa den publicerade menyn.", exception);
            publishedLunchDays = new ArrayList<>();
            errorMessage = "Menyn kunde inte hämtas just nu.";
        }
    }

    public List<LunchRatt> getLunchDishes() {
        return publishedLunchDays.stream()
                .flatMap(day -> day.getDishes().stream())
                .toList();
    }

    public List<LunchMenyDag> getLunchDays() {
        return publishedLunchDays;
    }

    public List<MenyRatt> getDinnerDishes() {
        return publishedDishes;
    }

    public List<MenyKategori> getDinnerCategories() {
        return groupDishes(getDinnerDishes());
    }

    private List<MenyKategori> groupDishes(List<MenyRatt> dishes) {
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

    private List<LunchMenyDag> buildLunchDays(LocalDate firstDate, LocalDate lastDate,
                                               Map<LocalDate, List<LunchRatt>> dishesByDate) {
        List<LunchMenyDag> days = new ArrayList<>();
        for (LocalDate date = firstDate; !date.isAfter(lastDate); date = date.plusDays(1)) {
            List<LunchRatt> dishes = dishesByDate.getOrDefault(date, List.of());
            if (dishes.isEmpty()) {
                continue;
            }
            String dayName = date.getDayOfWeek().getDisplayName(TextStyle.FULL, SWEDISH);
            dayName = dayName.substring(0, 1).toUpperCase(SWEDISH) + dayName.substring(1);
            days.add(new LunchMenyDag(date, dayName, dishes));
        }
        return days;
    }

    private LocalDate firstLunchDate(LocalDate today, LocalTime currentTime) {
        return switch (today.getDayOfWeek()) {
            case SATURDAY -> today.plusDays(2);
            case SUNDAY -> today.plusDays(1);
            default -> currentTime.isBefore(LocalTime.of(14, 0)) ? today : today.plusDays(1);
        };
    }

    public String getErrorMessage() {
        return errorMessage;
    }
}