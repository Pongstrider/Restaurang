package se.antonsskafferi.koksvy.schedule;

import java.time.Clock;

/** Riktig tid. Den enda klockan appen använder. */
public final class SystemKitchenClock implements KitchenClock {

    /** Systemklockan i restaurangens tidszon. */
    private final Clock clock = Clock.system(TimeAndDate.ZONE);

    @Override
    public long now() {
        return clock.millis();
    }
}
