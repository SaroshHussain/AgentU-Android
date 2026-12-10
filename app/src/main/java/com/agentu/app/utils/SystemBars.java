package com.agentu.app.utils;

import android.view.View;
import android.view.Window;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

public final class SystemBars {
    private SystemBars() {
    }

    public static void apply(Window window, View root, View bottomNavigation) {
        WindowCompat.enableEdgeToEdge(window);
        WindowCompat.getInsetsController(window, root).setAppearanceLightNavigationBars(true);
        if (bottomNavigation != null) {
            // Keep the navigation surface behind the system bar and apply its padding once.
            ViewCompat.setOnApplyWindowInsetsListener(bottomNavigation, (view, insets) -> insets);
        }
        ViewCompat.setOnApplyWindowInsetsListener(root, (view, insets) -> {
            Insets safe = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            int keyboardBottom = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom;
            boolean navigationVisible = bottomNavigation != null && bottomNavigation.getVisibility() == View.VISIBLE;
            int contentBottom = Math.max(keyboardBottom, navigationVisible ? 0 : safe.bottom);
            view.setPadding(safe.left, safe.top, safe.right, contentBottom);
            if (bottomNavigation != null) {
                bottomNavigation.setPadding(0, 0, 0, keyboardBottom == 0 ? safe.bottom : 0);
            }
            return insets;
        });
        ViewCompat.requestApplyInsets(root);
    }
}
