package se.antonsskafferi.koksvy.schedule;

/** Riktig tid. Den enda klockan appen använder. */
public final class SystemKitchenClock implements KitchenClock {

    @Override
    public long now() {
        return System.currentTimeMillis();
    }
}
