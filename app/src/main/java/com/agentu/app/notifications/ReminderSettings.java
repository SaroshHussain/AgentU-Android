package com.agentu.app.notifications;

import android.Manifest;
import android.app.NotificationManager;
import android.content.Intent;
import android.os.Build;
import android.provider.Settings;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import com.agentu.app.R;
import com.agentu.app.data.local.UserPreferences;
import com.agentu.app.utils.HoverAlertDialogBuilder;

public final class ReminderSettings {
    private final AppCompatActivity activity;
    private final UserPreferences preferences;
    private final ActivityResultLauncher<String> permission;

    public ReminderSettings(AppCompatActivity activity) {
        this.activity = activity;
        preferences = new UserPreferences(activity);
        permission = activity.registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
            if (granted) {
                postDemo();
            } else {
                Toast.makeText(activity, R.string.notification_blocked, Toast.LENGTH_LONG).show();
            }
        });
        ReminderNotifications.ensureChannel(activity);
    }

    public void show() {
        new HoverAlertDialogBuilder(activity)
                .setTitle(R.string.notifications)
                .setMultiChoiceItems(new CharSequence[]{activity.getString(R.string.enable_reminders)},
                        new boolean[]{preferences.remindersEnabled()}, (dialog, which, checked) -> setEnabled(checked))
                .setNegativeButton(R.string.ok, null)
                .setPositiveButton(R.string.send_test_reminder, (dialog, which) -> requestDemo())
                .show();
    }

    public void setEnabled(boolean enabled) {
        preferences.setRemindersEnabled(enabled);
        DeviceRegistration.sync(activity);
        if (!enabled) {
            activity.getSystemService(NotificationManager.class).cancelAll();
        }
    }

    private void requestDemo() {
        if (!preferences.remindersEnabled()) {
            Toast.makeText(activity, R.string.enable_reminders_first, Toast.LENGTH_SHORT).show();
            return;
        }
        if (Build.VERSION.SDK_INT >= 33 && !ReminderNotifications.hasPermission(activity)) {
            if (activity.shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)) {
                new HoverAlertDialogBuilder(activity).setMessage(R.string.notification_permission_explanation)
                        .setNegativeButton(R.string.cancel, null)
                        .setPositiveButton(R.string.ok, (dialog, which) -> launchPermission()).show();
            } else if (preferences.notificationPermissionRequested()) {
                showSettingsHelp();
            } else {
                launchPermission();
            }
            return;
        }
        postDemo();
    }

    private void launchPermission() {
        if (Build.VERSION.SDK_INT >= 33) {
            preferences.rememberNotificationPermissionRequest();
            permission.launch(Manifest.permission.POST_NOTIFICATIONS);
        }
    }

    private void postDemo() {
        if (!preferences.remindersEnabled()) {
            return;
        }
        if (ReminderNotifications.showDemo(activity)) {
            DeviceRegistration.sync(activity);
            Toast.makeText(activity, R.string.test_reminder_sent, Toast.LENGTH_SHORT).show();
        } else {
            showSettingsHelp();
        }
    }

    private void showSettingsHelp() {
        new HoverAlertDialogBuilder(activity).setMessage(R.string.notification_blocked)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.open_settings, (dialog, which) -> activity.startActivity(
                        new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                .putExtra(Settings.EXTRA_APP_PACKAGE, activity.getPackageName())))
                .show();
    }
}
