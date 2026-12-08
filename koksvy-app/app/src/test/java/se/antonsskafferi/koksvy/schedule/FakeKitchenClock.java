package se.antonsskafferi.koksvy.schedule;

/** Klocka för tester som man flyttar fram för hand. */
public final class FakeKitchenClock implements KitchenClock {

    /** En godtycklig dag, kl 00:00 (epoch ms). */
    public static final long DAY = 1_796_428_800_000L;

    private long now;

    public FakeKitchenClock(long now) {
        this.now = now;
    }

    /** Tid på testdagen. */
    public static long at(int hour, int minute) {
        return at(hour, minute, 0);
    }

    public static long at(int hour, int minute, int second) {
        return DAY + hour * 3_600_000L + minute * 60_000L + second * 1_000L;
    }

    public void set(long time) {
        now = time;
    }

    public void advanceMinutes(int minutes) {
        now += minutes * 60_000L;
    }

    @Override
    public long now() {
        return now;
    }
}
