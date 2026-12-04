package se.antonsskafferi.koksvy.data;

/**
 * Enkel "service locator". Här byter man mocken mot en riktig backend, t.ex.
 * <pre>
 *     instance = new FirebaseOrderRepository(FirebaseFirestore.getInstance());
 * </pre>
 * Repositoryt lever så länge appen lever, så lapparna finns kvar efter utloggning/inloggning.
 */
public final class RepositoryProvider {

    private static OrderRepository instance;

    private RepositoryProvider() {
    }

    public static synchronized OrderRepository get() {
        if (instance == null) {
            instance = new MockOrderRepository();
        }
        return instance;
    }
}
