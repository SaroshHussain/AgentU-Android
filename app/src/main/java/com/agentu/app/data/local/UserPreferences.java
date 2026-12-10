package com.agentu.app.data.local;

import android.content.Context;
import android.content.SharedPreferences;

public final class UserPreferences {
    private final SharedPreferences preferences;

    public UserPreferences(Context context) {
        preferences = context.getSharedPreferences("agentu_preferences", Context.MODE_PRIVATE);
    }

    public boolean remindersEnabled() {
        return preferences.getBoolean("reminders_enabled", false);
    }

    public void setRemindersEnabled(boolean enabled) {
        preferences.edit().putBoolean("reminders_enabled", enabled).apply();
    }

    public boolean notificationPermissionRequested() {
        return preferences.getBoolean("notification_permission_requested", false);
    }

    public void rememberNotificationPermissionRequest() {
        preferences.edit().putBoolean("notification_permission_requested", true).apply();
    }
}
