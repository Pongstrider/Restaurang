package se.antonsskafferi.koksvy.data;

import android.content.Context;

import se.antonsskafferi.koksvy.BuildConfig;

/** Backend-adressen som köksvyn använder. Sparas i appen; standard kommer från BuildConfig. */
public final class BackendAddress {
    private static final String PREFERENCES = "backend_settings";
    private static final String URL = "api_url";

    private BackendAddress() {}

    public static String get(Context context) {
        return context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
                .getString(URL, BuildConfig.RESTAURANT_API_URL);
    }

    public static void save(Context context, String address) {
        context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
                .edit().putString(URL, address).apply();
    }
}
