package se.antonsskafferi.koksvy.net;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;

/**
 * true = uppkopplad, false = ingen anslutning. Lyssnar med ConnectivityManager.NetworkCallback
 * så länge någon observerar.
 */
public class NetworkStatusLiveData extends LiveData<Boolean> {

    private final ConnectivityManager connectivityManager;

    private final ConnectivityManager.NetworkCallback callback = new ConnectivityManager.NetworkCallback() {
        @Override
        public void onAvailable(@NonNull Network network) {
            postValue(true);
        }

        @Override
        public void onCapabilitiesChanged(@NonNull Network network, @NonNull NetworkCapabilities caps) {
            postValue(caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET));
        }

        @Override
        public void onLost(@NonNull Network network) {
            postValue(false);
        }

        @Override
        public void onUnavailable() {
            postValue(false);
        }
    };

    public NetworkStatusLiveData(Context context) {
        connectivityManager = (ConnectivityManager) context.getApplicationContext()
                .getSystemService(Context.CONNECTIVITY_SERVICE);
    }

    @Override
    protected void onActive() {
        setValue(isConnectedNow());
        connectivityManager.registerDefaultNetworkCallback(callback);
    }

    @Override
    protected void onInactive() {
        try {
            connectivityManager.unregisterNetworkCallback(callback);
        } catch (IllegalArgumentException ignored) {
            // Var inte registrerad.
        }
    }

    private boolean isConnectedNow() {
        Network network = connectivityManager.getActiveNetwork();
        if (network == null) return false;
        NetworkCapabilities caps = connectivityManager.getNetworkCapabilities(network);
        return caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
    }
}
