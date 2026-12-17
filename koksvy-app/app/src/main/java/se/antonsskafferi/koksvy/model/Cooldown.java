package se.antonsskafferi.koksvy.model;

import java.util.Objects;

/**
 * Hur en rättgångs väntetid (nedkylning) räknades ut, t.ex.
 * "Förrätt klar → 25 min avstånd − 18 min tillagning = 7 min väntan".
 * Oföränderlig.
 */
public final class Cooldown {

    /** Rättgången som blev klar. */
    private final Course after;
    /** Önskat avstånd mellan rättgångarna (minuter). */
    private final int intervalMinutes;
    /** Tillagningstid för nästa rättgång (minuter). */
    private final int prepMinutes;
    /** max(0, intervalMinutes − prepMinutes). */
    private final int cooldownMinutes;

    public Cooldown(Course after, int intervalMinutes, int prepMinutes) {
        this.after = after;
        this.intervalMinutes = intervalMinutes;
        this.prepMinutes = prepMinutes;
        this.cooldownMinutes = Math.max(0, intervalMinutes - prepMinutes);
    }

    public Course getAfter() { return after; }
    public int getIntervalMinutes() { return intervalMinutes; }
    public int getPrepMinutes() { return prepMinutes; }
    public int getCooldownMinutes() { return cooldownMinutes; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Cooldown)) return false;
        Cooldown c = (Cooldown) o;
        return after == c.after && intervalMinutes == c.intervalMinutes && prepMinutes == c.prepMinutes;
    }

    @Override
    public int hashCode() {
        return Objects.hash(after, intervalMinutes, prepMinutes);
    }

    @Override
    public String toString() {
        return after.getLabel() + " klar → " + intervalMinutes + " − " + prepMinutes + " = " + cooldownMinutes + " min";
    }
}
