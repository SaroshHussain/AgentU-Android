package com.agentu.app.notifications;

import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;

import com.agentu.app.R;
import com.agentu.app.ui.auth.LoginActivity;

public final class ReminderNotifications {
    public static final String CHANNEL_ID = "assignment_reminders";
    public static final int DEMO_ID = 1;
    private static final String DEMO_TAG = "demo";
    private static final String PUSH_TAG = "assignment";

    private ReminderNotifications() {
    }

    public static void ensureChannel(Context context) {
        manager(context).createNotificationChannel(new NotificationChannel(CHANNEL_ID,
                context.getString(R.string.reminder_channel), NotificationManager.IMPORTANCE_DEFAULT));
    }

    public static boolean hasPermission(Context context) {
        return Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(context,
                Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
    }

    public static boolean showDemo(Context context) {
        return show(context, DEMO_TAG, DEMO_ID, R.string.demo_reminder_title, R.string.demo_reminder_body);
    }

    public static void showAssignmentReminder(Context context, String messageId) {
        show(context, PUSH_TAG, messageId == null ? 0 : messageId.hashCode(),
                R.string.reminder_channel, R.string.assignment_reminder_body);
    }

    private static boolean show(Context context, String tag, int id, int title, int body) {
        ensureChannel(context);
        NotificationManager manager = manager(context);
        if (!hasPermission(context) || !manager.areNotificationsEnabled()
                || manager.getNotificationChannel(CHANNEL_ID).getImportance() == NotificationManager.IMPORTANCE_NONE) {
            return false;
        }
        Intent open = new Intent(context, LoginActivity.class);
        PendingIntent content = PendingIntent.getActivity(context, 0, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        NotificationCompat.Builder notification = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(context.getString(title))
                .setContentText(context.getString(body))
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setAutoCancel(true)
                .setContentIntent(content);
        try {
            manager.notify(tag, id, notification.build());
            return true;
        } catch (SecurityException exception) {
            return false; // The OS permission can change between the check and the post.
        }
    }

    private static NotificationManager manager(Context context) {
        return context.getSystemService(NotificationManager.class);
    }
}
