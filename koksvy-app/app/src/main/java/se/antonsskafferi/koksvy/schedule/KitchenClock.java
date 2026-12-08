package se.antonsskafferi.koksvy.schedule;

/**
 * Köksklockan (epoch ms). Appen använder bara {@link SystemKitchenClock}; interfacet finns
 * för att testerna ska kunna använda en klocka som man flyttar fram för hand.
 */
public interface KitchenClock {
    long now();
}
