package se.antonsskafferi.koksvy.model;

import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * En rätt på en lapp, t.ex. "2 st Oxfilé med rödvinssås".
 * portions innehåller bara portioner med ändringar; saknas en portion = inga ändringar.
 */
public final class Dish {

    private final int quantity;
    private final String name;
    /** Stekgrad och tillbehör, t.ex. "Medium · Pommes frites". Visas under namnet. */
    @Nullable private final String options;
    private final List<Portion> portions;

    public Dish(int quantity, String name, List<Portion> portions) {
        this(quantity, name, null, portions);
    }

    public Dish(int quantity, String name, @Nullable String options, List<Portion> portions) {
        this.quantity = quantity;
        this.name = name;
        this.options = options;
        this.portions = Collections.unmodifiableList(new ArrayList<>(portions));
    }

    public static Dish of(int quantity, String name, Portion... portions) {
        return new Dish(quantity, name, Arrays.asList(portions));
    }

    public int getQuantity() {
        return quantity;
    }

    public String getName() {
        return name;
    }

    @Nullable
    public String getOptions() {
        return options;
    }

    public List<Portion> getPortions() {
        return portions;
    }

    /** Portioner som faktiskt har önskemål eller allergi. */
    public List<Portion> getChangedPortions() {
        List<Portion> changed = new ArrayList<>();
        for (Portion p : portions) {
            if (p.hasChanges()) changed.add(p);
        }
        return changed;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Dish)) return false;
        Dish d = (Dish) o;
        return quantity == d.quantity && name.equals(d.name) && Objects.equals(options, d.options)
                && portions.equals(d.portions);
    }

    @Override
    public int hashCode() {
        return Objects.hash(quantity, name, options, portions);
    }
}
