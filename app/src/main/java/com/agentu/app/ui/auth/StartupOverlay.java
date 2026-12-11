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
    private static final long SPLASH_VISIBLE_MILLIS = 2000L;
    private boolean splashElapsed;
    private Runnable pending;

    StartupOverlay(AppCompatActivity activity, SplashScreen splash, boolean coldStart) {
        splashElapsed = !coldStart;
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
            splashElapsed = true;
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
        // Count the hold once, from the frame after the first artwork draw.
        OneShotPreDrawListener.add(artwork, () -> artwork.postOnAnimation(
                () -> artwork.postDelayed(releaseNavigation, SPLASH_VISIBLE_MILLIS)));
    }

    void whenReady(State state, Runnable action) {
        if (state == State.CHECKING) {
            return;
        }
        if (splashElapsed) {
            action.run();
        } else {
            pending = action;
        }
    }
}
