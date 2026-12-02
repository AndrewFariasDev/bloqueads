package com.bloqueads;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.Window;
import android.view.WindowInsetsController;

import com.bloqueads.controller.VpnController;
import com.bloqueads.view.MainView;

/**
 * Entry Activity hosting the programmatic MainView and delegating VPN actions to VpnController.
 */
public class MainActivity extends Activity {

    private static final int COLOR_DARK_CANVAS = Color.parseColor("#111214");

    private MainView mainView;
    private VpnController controller;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        configureSystemBars();
        mainView = new MainView(this);
        controller = new VpnController(this, mainView);
        setContentView(mainView.getRootView());
        if (savedInstanceState == null) {
            mainView.playIntroAnimation();
        }
    }

    @SuppressWarnings("deprecation")
    private void configureSystemBars() {
        Window window = getWindow();
        if (window == null) {
            return;
        }
        window.getDecorView().setBackgroundColor(COLOR_DARK_CANVAS);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.setDecorFitsSystemWindows(false);
            WindowInsetsController insetsController = window.getInsetsController();
            if (insetsController != null) {
                int lightMask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                        | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                insetsController.setSystemBarsAppearance(0, lightMask);
            }
        } else {
            window.setStatusBarColor(COLOR_DARK_CANVAS);
            int flags = window.getDecorView().getSystemUiVisibility()
                    & ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                window.setNavigationBarColor(COLOR_DARK_CANVAS);
                flags &= ~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            }
            window.getDecorView().setSystemUiVisibility(flags);
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        controller.attach();
    }

    @Override
    protected void onStop() {
        controller.detach();
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        if (mainView != null) {
            mainView.cancelAnimations();
        }
        super.onDestroy();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        controller.onActivityResult(requestCode, resultCode);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        controller.onRequestPermissionsResult(requestCode);
    }
}
