package com.bloqueads.network;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.net.VpnService;
import android.os.Build;

import com.bloqueads.model.UserPreferences;

/**
 * Automatically starts the VPN sinkhole on device boot when enabled and previously authorized.
 */
public class BootReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        if (context == null || intent == null) {
            return;
        }
        if (!Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) {
            return;
        }
        if (!UserPreferences.isAutoStartEnabled(context)) {
            return;
        }
        if (VpnService.prepare(context) != null) {
            return;
        }

        Intent serviceIntent = new Intent(context, AdBlockVpnService.class);
        serviceIntent.setAction(AdBlockVpnService.ACTION_START);
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(serviceIntent);
            } else {
                context.startService(serviceIntent);
            }
        } catch (RuntimeException ignored) {
            // Android 12+ background FGS restrictions may prevent start if system policy forbids it
        }
    }
}
