package com.kira.kdownloader.settings.platform;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;

import androidx.annotation.Nullable;

import com.kira.kdownloader.settings.NetworkType;

/** Decides whether a download may use the current connection. */
public final class WifiPolicy {
    public static final String BLOCKED_MESSAGE =
            "Downloads are set to Wi-Fi only. Connect to Wi-Fi, or change this in Settings > Network.";

    private WifiPolicy() {}

    public static boolean allows(Context context, NetworkType allowed) {
        if (allowed == NetworkType.ANY) return true;
        ConnectivityManager manager = context.getSystemService(ConnectivityManager.class);
        return allows(allowed, manager.getNetworkCapabilities(manager.getActiveNetwork()));
    }

    /** A VPN reports the transports below it, so a VPN over mobile data is still mobile data. */
    public static boolean allows(NetworkType allowed, @Nullable NetworkCapabilities capabilities) {
        return allowed == NetworkType.ANY || capabilities != null
                && !capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
                && (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
                || capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET));
    }
}
