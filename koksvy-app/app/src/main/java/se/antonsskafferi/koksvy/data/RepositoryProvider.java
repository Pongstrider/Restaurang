package se.antonsskafferi.koksvy.data;

import se.antonsskafferi.koksvy.schedule.KitchenClock;
import se.antonsskafferi.koksvy.schedule.ScheduleConfig;
import se.antonsskafferi.koksvy.schedule.SystemKitchenClock;

/**
 * Enkel "service locator". Här byter man mocken mot en riktig backend, t.ex.
 * <pre>
 *     instance = new FirebaseOrderRepository(FirebaseFirestore.getInstance());
 * </pre>
 * Repositoryt lever så länge appen lever, så lapparna finns kvar efter utloggning/inloggning.
 */
public final class RepositoryProvider {

    /** Riktig tid – den enda klockan appen använder. */
    private static final KitchenClock CLOCK = new SystemKitchenClock();

    /** Schemaläggningens inställningar; ändras i {@link ScheduleConfig#defaults()}. */
    private static final ScheduleConfig CONFIG = ScheduleConfig.defaults();

    private static OrderRepository instance;

    private RepositoryProvider() {
    }

    public static synchronized OrderRepository get() {
        if (instance == null) {
            instance = new MockOrderRepository(CLOCK, CONFIG);
        }
        return instance;
    }

    public static KitchenClock clock() {
        return CLOCK;
    }

    public static ScheduleConfig config() {
        return CONFIG;
    }
}
