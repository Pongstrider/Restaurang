package se.antonsskafferi.koksvy.schedule;

/**
 * Köksklockan (epoch ms). Appen använder {@link SystemKitchenClock}.
 */
public interface KitchenClock {
    long now();
}
