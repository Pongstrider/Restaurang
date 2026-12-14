package se.antonsskafferi.koksvy.data;

import android.content.Context;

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

    /** false = backend på Payara, true = gamla mock-repot med påhittade beställningar. */
    public static final boolean USE_MOCK = false;

    /** Riktig tid – den enda klockan appen använder. */
    private static final KitchenClock CLOCK = new SystemKitchenClock();

    /** Schemaläggningens inställningar; ändras i {@link ScheduleConfig#defaults()}. */
    private static final ScheduleConfig CONFIG = ScheduleConfig.defaults();

    private static OrderRepository instance;

    private RepositoryProvider() {
    }

    /** Backend-adressen läses från {@link BackendAddress} (sparad i appen, annars BuildConfig). */
    public static synchronized OrderRepository get(Context context) {
        if (instance == null) {
            instance = USE_MOCK
                    ? new MockOrderRepository(CLOCK, CONFIG)
                    : new PayaraOrderRepository(BackendAddress.get(context.getApplicationContext()), CLOCK, CONFIG);
        }
        return instance;
    }

    /** Byter backend-adress medan appen kör. Nästa hämtning går till den nya adressen. */
    public static synchronized void setBaseUrl(String baseUrl) {
        if (instance instanceof PayaraOrderRepository) {
            ((PayaraOrderRepository) instance).setBaseUrl(baseUrl);
        }
    }

    public static KitchenClock clock() {
        return CLOCK;
    }

    public static ScheduleConfig config() {
        return CONFIG;
    }
}
