package com.agentu.app.data.local;

import android.content.Context;
import android.content.SharedPreferences;

public final class DemoSession {
    private static final String ACTIVE = "demo_active";
    private final SharedPreferences preferences;

    public DemoSession(Context context) {
        preferences = context.getSharedPreferences("agentu_demo", Context.MODE_PRIVATE);
    }

    public boolean isActive() {
        return preferences.getBoolean(ACTIVE, false);
    }

    public boolean setActive(boolean active) {
        return preferences.edit().putBoolean(ACTIVE, active).commit();
    }
}
