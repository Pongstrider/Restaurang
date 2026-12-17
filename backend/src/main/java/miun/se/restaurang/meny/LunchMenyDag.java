package miun.se.restaurang.meny;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.List;

public class LunchMenyDag implements Serializable {
    private static final long serialVersionUID = 1L;

    private final LocalDate date;
    private final String name;
    private final List<LunchRatt> dishes;

    public LunchMenyDag(LocalDate date, String name, List<LunchRatt> dishes) {
        this.date = date;
        this.name = name;
        this.dishes = dishes;
    }

    public LocalDate getDate() {
        return date;
    }

    public String getName() {
        return name;
    }

    public List<LunchRatt> getDishes() {
        return dishes;
    }
}