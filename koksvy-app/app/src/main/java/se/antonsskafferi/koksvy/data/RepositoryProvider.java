package se.antonsskafferi.koksvy.data;

import se.antonsskafferi.koksvy.BuildConfig;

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

    /** Backend-API:t på Payara. Standard 10.0.2.2 (datorn sedd från emulatorn); ändras med -PrestaurantApiUrl eller i appen. */
    public static final String BASE_URL = BuildConfig.RESTAURANT_API_URL;

    /** Riktig tid – den enda klockan appen använder. */
    private static final KitchenClock CLOCK = new SystemKitchenClock();

    /** Schemaläggningens inställningar; ändras i {@link ScheduleConfig#defaults()}. */
    private static final ScheduleConfig CONFIG = ScheduleConfig.defaults();

    private static OrderRepository instance;
    private static String currentUrl;

    private RepositoryProvider() {
    }

    public static synchronized OrderRepository get() {
        if (instance == null) {
            instance = USE_MOCK
                    ? new MockOrderRepository(CLOCK, CONFIG)
                    : new PayaraOrderRepository(currentUrl != null ? currentUrl : BASE_URL, CLOCK, CONFIG);
        }
        return instance;
    }

    public static synchronized OrderRepository get(Context context) {
        String savedUrl = BackendAddress.get(context);
        if (instance == null || (currentUrl != null && !currentUrl.equals(savedUrl))) {
            currentUrl = savedUrl;
            instance = USE_MOCK
                    ? new MockOrderRepository(CLOCK, CONFIG)
                    : new PayaraOrderRepository(currentUrl, CLOCK, CONFIG);
        }
        return instance;
    }

    /**
     * Byter adress på det repository som redan används. Ett nytt repository skulle inte nås av
     * vyn (den håller kvar det gamla) och det gamla skulle fortsätta fråga fel adress.
     */
    public static synchronized void setBaseUrl(String url) {
        currentUrl = url;
        if (instance instanceof PayaraOrderRepository) {
            ((PayaraOrderRepository) instance).setBaseUrl(url);
        } else if (instance == null) {
            get();
        }
    }

    public static KitchenClock clock() {
        return CLOCK;
    }

    public static ScheduleConfig config() {
        return CONFIG;
    }
}

