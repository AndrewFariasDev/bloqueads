package com.bloqueads.network;

import android.app.PendingIntent;
import android.content.Intent;
import android.net.VpnService;
import android.os.Build;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

import com.bloqueads.MainActivity;
import com.bloqueads.model.VpnState;

/**
 * Quick Settings tile allowing one-tap toggle of BloqueAds from the Android notification shade.
 */
public class AdBlockTileService extends TileService implements VpnState.Listener {

    @Override
    public void onStartListening() {
        super.onStartListening();
        VpnState.addListener(this);
        updateTile(VpnState.getStatus(), VpnState.getBlockedCount());
    }

    @Override
    public void onStopListening() {
        VpnState.removeListener(this);
        super.onStopListening();
    }

    @Override
    public void onClick() {
        super.onClick();
        VpnState.Status current = VpnState.getStatus();
        if (current == VpnState.Status.RUNNING || current == VpnState.Status.STARTING) {
            Intent stopIntent = new Intent(this, AdBlockVpnService.class);
            stopIntent.setAction(AdBlockVpnService.ACTION_STOP);
            startService(stopIntent);
            return;
        }

        if (VpnService.prepare(this) != null) {
            openMainActivity();
            return;
        }

        VpnState.setStatus(VpnState.Status.STARTING);
        Intent startIntent = new Intent(this, AdBlockVpnService.class);
        startIntent.setAction(AdBlockVpnService.ACTION_START);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(startIntent);
        } else {
            startService(startIntent);
        }
    }

    @Override
    public void onStateChanged(
            VpnState.Status status,
            long totalQueries,
            long blockedQueries,
            String lastBlockedDomain
    ) {
        updateTile(status, blockedQueries);
    }

    private void updateTile(VpnState.Status status, long blockedQueries) {
        Tile tile = getQsTile();
        if (tile == null) {
            return;
        }
        boolean active = (status == VpnState.Status.RUNNING);
        tile.setState(active ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
        tile.setLabel("BloqueAds");
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.setSubtitle(active ? ("Activa \u00b7 " + blockedQueries + " bloq.") : "Inactiva");
        }
        tile.updateTile();
    }

    @SuppressWarnings("deprecation")
    private void openMainActivity() {
        Intent launchIntent = new Intent(this, MainActivity.class);
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            PendingIntent pending = PendingIntent.getActivity(
                    this,
                    0,
                    launchIntent,
                    PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT
            );
            startActivityAndCollapse(pending);
        } else {
            startActivityAndCollapse(launchIntent);
        }
    }
}
