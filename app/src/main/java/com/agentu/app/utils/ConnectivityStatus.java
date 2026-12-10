package com.agentu.app.utils;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;

public final class ConnectivityStatus extends LiveData<Boolean> {
    private final ConnectivityManager manager;
    private final ConnectivityManager.NetworkCallback callback = new ConnectivityManager.NetworkCallback() {
        @Override public void onCapabilitiesChanged(@NonNull Network network, @NonNull NetworkCapabilities capabilities) {
            postValue(capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED));
        }

        @Override public void onLost(@NonNull Network network) {
            postValue(false);
        }
    };

    public ConnectivityStatus(Context context) {
        manager = context.getApplicationContext().getSystemService(ConnectivityManager.class);
    }

    private boolean connected() {
        Network network = manager.getActiveNetwork();
        NetworkCapabilities capabilities = network == null ? null : manager.getNetworkCapabilities(network);
        return capabilities != null && capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
    }

    @Override
    protected void onActive() {
        manager.registerDefaultNetworkCallback(callback);
        setValue(connected());
    }

    @Override
    protected void onInactive() {
        manager.unregisterNetworkCallback(callback);
    }
}
