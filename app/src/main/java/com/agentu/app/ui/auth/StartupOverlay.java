package com.agentu.app.ui.auth;

import android.view.View;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.splashscreen.SplashScreen;
import androidx.core.view.OneShotPreDrawListener;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.agentu.app.R;
import com.agentu.app.viewmodel.SessionViewModel.State;

/** Draws the launch artwork while the session is checked. */
final class StartupOverlay {
    private boolean artworkReady;
    private Runnable pending;

    StartupOverlay(AppCompatActivity activity, SplashScreen splash, boolean coldStart) {
        artworkReady = !coldStart;
        if (!coldStart) {
            return;
        }
        View artwork = activity.getLayoutInflater().inflate(R.layout.view_agentu_splash, null);
        activity.getWindow().setBackgroundDrawableResource(R.color.splash_green);
        activity.setContentView(artwork);
        WindowCompat.enableEdgeToEdge(activity.getWindow());
        WindowInsetsControllerCompat bars = WindowCompat.getInsetsController(activity.getWindow(), artwork);
        bars.setAppearanceLightStatusBars(false);
        bars.setAppearanceLightNavigationBars(false);
        Runnable releaseNavigation = () -> {
            if (!artwork.isAttachedToWindow() || activity.isDestroyed() || activity.isFinishing()) {
                return;
            }
            artworkReady = true;
            if (pending != null) {
                Runnable action = pending;
                pending = null;
                action.run();
            }
        };

        splash.setOnExitAnimationListener(provider -> {
            provider.remove();
            artwork.postOnAnimation(() -> {
                if (artwork.isAttachedToWindow()) {
                    bars.setAppearanceLightStatusBars(false);
                }
            });
        });
        OneShotPreDrawListener.add(artwork, () -> artwork.postOnAnimation(releaseNavigation));
    }

    void whenReady(State state, Runnable action) {
        if (state == State.CHECKING) {
            return;
        }
        if (artworkReady) {
            action.run();
        } else {
            pending = action;
        }
    }
}
