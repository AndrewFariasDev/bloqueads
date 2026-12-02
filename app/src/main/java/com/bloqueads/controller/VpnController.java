package com.bloqueads.controller;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.VpnService;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

import com.bloqueads.model.UserPreferences;
import com.bloqueads.model.VpnState;
import com.bloqueads.network.AdBlockVpnService;
import com.bloqueads.view.MainView;
import com.bloqueads.view.SettingsDialogs;

/**
 * MVC Controller connecting MainActivity/MainView with AdBlockVpnService, VpnState, and SettingsDialogs.
 */
public final class VpnController implements VpnState.Listener, SettingsDialogs.Callbacks {

    public static final int REQUEST_CODE_VPN = 100;
    public static final int REQUEST_CODE_NOTIFICATIONS = 101;

    private final Activity activity;
    private final MainView mainView;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    public VpnController(Activity activity, MainView mainView) {
        this.activity = activity;
        this.mainView = mainView;
        this.mainView.setOnToggleClickListener(v -> onToggleRequested());
        this.mainView.setOnSettingsClickListener(v -> SettingsDialogs.showSettingsMenu(activity, this));
    }

    public void attach() {
        VpnState.addListener(this);
        mainView.render(
                VpnState.getStatus(),
                VpnState.getTotalQueriesCount(),
                VpnState.getBlockedCount(),
                VpnState.getLastBlockedDomain()
        );
    }

    public void detach() {
        VpnState.removeListener(this);
    }

    public void onToggleRequested() {
        VpnState.Status currentStatus = VpnState.getStatus();
        if (currentStatus == VpnState.Status.RUNNING || currentStatus == VpnState.Status.STARTING) {
            stopVpnService();
            return;
        }

        Intent prepareIntent = VpnService.prepare(activity);
        if (prepareIntent != null) {
            activity.startActivityForResult(prepareIntent, REQUEST_CODE_VPN);
        } else {
            requestNotificationPermissionThenStart();
        }
    }

    public void onActivityResult(int requestCode, int resultCode) {
        if (requestCode == REQUEST_CODE_VPN) {
            if (resultCode == Activity.RESULT_OK) {
                requestNotificationPermissionThenStart();
            } else {
                VpnState.setStatus(VpnState.Status.STOPPED);
            }
        }
    }

    public void onRequestPermissionsResult(int requestCode) {
        if (requestCode == REQUEST_CODE_NOTIFICATIONS) {
            startVpnService();
        }
    }

    private void requestNotificationPermissionThenStart() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && !UserPreferences.wasNotificationsAsked(activity)
                && activity.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            UserPreferences.markNotificationsAsked(activity);
            activity.requestPermissions(
                    new String[]{Manifest.permission.POST_NOTIFICATIONS},
                    REQUEST_CODE_NOTIFICATIONS
            );
            return;
        }
        startVpnService();
    }

    private void startVpnService() {
        VpnState.setStatus(VpnState.Status.STARTING);
        dispatchServiceAction(AdBlockVpnService.ACTION_START, true);
    }

    private void stopVpnService() {
        dispatchServiceAction(AdBlockVpnService.ACTION_STOP, false);
    }

    @Override
    public void onRulesUpdated() {
        if (VpnState.getStatus() == VpnState.Status.RUNNING) {
            dispatchServiceAction(AdBlockVpnService.ACTION_RELOAD_RULES, false);
        }
    }

    @Override
    public void onExcludedAppsUpdated() {
        if (VpnState.getStatus() == VpnState.Status.RUNNING) {
            dispatchServiceAction(AdBlockVpnService.ACTION_RESTART, true);
        }
    }

    private void dispatchServiceAction(String action, boolean foreground) {
        Intent intent = new Intent(activity, AdBlockVpnService.class);
        intent.setAction(action);
        if (foreground && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            activity.startForegroundService(intent);
        } else {
            activity.startService(intent);
        }
    }

    @Override
    public void onStateChanged(
            final VpnState.Status status,
            final long totalQueries,
            final long blockedQueries,
            final String lastBlockedDomain
    ) {
        mainHandler.post(() -> mainView.render(status, totalQueries, blockedQueries, lastBlockedDomain));
    }
}
