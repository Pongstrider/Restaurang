package se.antonsskafferi.koksvy.schedule;

import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import se.antonsskafferi.koksvy.model.Course;
import se.antonsskafferi.koksvy.model.Dish;

/**
 * Inställningar för schemaläggningen (alla tider i minuter). Oföränderlig.
 * Standardvärdena ligger samlade i {@link #defaults()} så att de är lätta att ändra i koden.
 */
public final class ScheduleConfig {

    private static final long MINUTE_MS = 60_000L;

    /** Önskat avstånd mellan två rättgångar, nyckel = "FRÅN>TILL". */
    private final Map<String, Integer> intervals;
    private final Map<Course, Integer> defaultPrep;
    /** Tillagningstid per rätt (namn -> minuter). */
    private final Map<String, Integer> dishPrep;
    private final Map<Course, Integer> maxWait;
    private final double agingFactor;
    private final int pinnedCount;
    private final int delayStepMinutes;

    private ScheduleConfig(Builder b) {
        this.intervals = Collections.unmodifiableMap(new HashMap<>(b.intervals));
        this.defaultPrep = Collections.unmodifiableMap(new EnumMap<>(b.defaultPrep));
        this.dishPrep = Collections.unmodifiableMap(new HashMap<>(b.dishPrep));
        this.maxWait = Collections.unmodifiableMap(new EnumMap<>(b.maxWait));
        this.agingFactor = b.agingFactor;
        this.pinnedCount = b.pinnedCount;
        this.delayStepMinutes = b.delayStepMinutes;
    }

    /** Restaurangens standardvärden. */
    public static ScheduleConfig defaults() {
        return builder().build();
    }

    /** En byggare som börjar från standardvärdena. */
    public static Builder builder() {
        return new Builder();
    }

    // ---------------------------------------------------------------- Uträkningar

    /** Önskat avstånd (minuter) från en rättgång till nästa. 0 om paret saknas. */
    public int intervalMinutes(Course from, Course to) {
        Integer v = intervals.get(key(from, to));
        return v == null ? 0 : v;
    }

    /**
     * Tillagningstid för en rättgång = den längsta tillagningstiden bland rätterna.
     * En rätt använder sitt eget värde om det finns, annars rättgångens standard.
     * Antalet portioner påverkar inte tiden.
     */
    public int prepMinutes(Course course, List<Dish> dishes) {
        int fallback = defaultPrepMinutes(course);
        if (dishes == null || dishes.isEmpty()) return fallback;
        int max = 0;
        for (Dish d : dishes) {
            Integer own = dishPrep.get(d.getName());
            max = Math.max(max, own != null ? own : fallback);
        }
        return max;
    }

    public int defaultPrepMinutes(Course course) {
        Integer v = defaultPrep.get(course);
        return v == null ? 0 : v;
    }

    /** Max väntetid W i aktiva kön för rättgången (minuter). */
    public int maxWaitMinutes(Course course) {
        Integer v = maxWait.get(course);
        return v == null ? 0 : v;
    }

    public long maxWaitMillis(Course course) {
        return maxWaitMinutes(course) * MINUTE_MS;
    }

    /** Åldrandefaktorn a i prioritetsnyckeln deadline − a × väntat. */
    public double getAgingFactor() { return agingFactor; }

    /** Antal låsta kort överst i "Alla". */
    public int getPinnedCount() { return pinnedCount; }

    public int getDelayStepMinutes() { return delayStepMinutes; }

    public long getDelayStepMillis() { return delayStepMinutes * MINUTE_MS; }

    private static String key(Course from, Course to) {
        return from.name() + ">" + to.name();
    }

    // ---------------------------------------------------------------- Byggare

    public static final class Builder {
        private final Map<String, Integer> intervals = new HashMap<>();
        private final Map<Course, Integer> defaultPrep = new EnumMap<>(Course.class);
        private final Map<String, Integer> dishPrep = new HashMap<>();
        private final Map<Course, Integer> maxWait = new EnumMap<>(Course.class);
        private double agingFactor = 1.0;
        private int pinnedCount = 2;
        private int delayStepMinutes = 5;

        private Builder() {
            // Önskat avstånd mellan rättgångar
            interval(Course.FORRATT, Course.HUVUDRATT, 25);
            interval(Course.HUVUDRATT, Course.EFTERRATT, 20);
            interval(Course.FORRATT, Course.EFTERRATT, 25); // ingen huvudrätt

            // Standard tillagningstid per rättgång
            defaultPrep(Course.FORRATT, 8);
            defaultPrep(Course.HUVUDRATT, 15);
            defaultPrep(Course.EFTERRATT, 6);

            // Tillagningstid per rätt (valfri lista)
            dishPrep("Oxfilé med rödvinssås", 18);
            dishPrep("Hjortytterfilé", 16);
            dishPrep("Bakad röding", 12);
            dishPrep("Chokladmousse", 3);
            dishPrep("Vaniljpannacotta", 3);

            // Max väntetid W i aktiva kön
            maxWait(Course.FORRATT, 10);
            maxWait(Course.HUVUDRATT, 15);
            maxWait(Course.EFTERRATT, 10);
        }

        public Builder interval(Course from, Course to, int minutes) {
            intervals.put(key(from, to), minutes);
            return this;
        }

        public Builder defaultPrep(Course course, int minutes) {
            defaultPrep.put(course, minutes);
            return this;
        }

        public Builder dishPrep(String dishName, int minutes) {
            dishPrep.put(dishName, minutes);
            return this;
        }

        public Builder maxWait(Course course, int minutes) {
            maxWait.put(course, minutes);
            return this;
        }

        public Builder agingFactor(double a) {
            this.agingFactor = a;
            return this;
        }

        public Builder pinnedCount(int n) {
            this.pinnedCount = Math.max(0, n);
            return this;
        }

        public Builder delayStepMinutes(int minutes) {
            this.delayStepMinutes = minutes;
            return this;
        }

        public ScheduleConfig build() {
            return new ScheduleConfig(this);
        }
    }
}
