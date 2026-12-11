package com.agentu.app.notifications;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.Nullable;

import com.agentu.app.data.remote.RemoteSession;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Stores delivery metadata and read flags separately for each signed-in account. */
public final class NotificationInbox {
    private static final String READ = "read";
    private static final String REMINDER = "reminder:";
    private final SharedPreferences preferences;

    public NotificationInbox(Context context, @Nullable RemoteSession session) {
        String account = session == null ? "demo" : session.notificationStorageKey();
        preferences = context.getSharedPreferences("notification_inbox_" + account, Context.MODE_PRIVATE);
    }

    public void recordReminder(@Nullable String messageId, long sentAt) {
        long time = sentAt > 0 ? sentAt : System.currentTimeMillis();
        String key = REMINDER + (messageId == null ? Long.toString(time) : messageId);
        if (!preferences.contains(key)) {
            preferences.edit().putLong(key, time).apply();
        }
    }

    public List<Reminder> reminders() {
        List<Reminder> reminders = new ArrayList<>();
        for (Map.Entry<String, ?> entry : preferences.getAll().entrySet()) {
            if (entry.getKey().startsWith(REMINDER) && entry.getValue() instanceof Long) {
                reminders.add(new Reminder(entry.getKey(), Instant.ofEpochMilli((Long) entry.getValue())));
            }
        }
        return reminders;
    }

    public Set<String> readIds() {
        return preferences.getStringSet(READ, java.util.Collections.emptySet());
    }

    public void markRead(List<String> ids) {
        Set<String> read = new HashSet<>(readIds());
        if (read.addAll(ids)) {
            preferences.edit().putStringSet(READ, read).apply();
        }
    }

    public void listen(SharedPreferences.OnSharedPreferenceChangeListener listener) {
        preferences.registerOnSharedPreferenceChangeListener(listener);
    }

    public void stopListening(SharedPreferences.OnSharedPreferenceChangeListener listener) {
        preferences.unregisterOnSharedPreferenceChangeListener(listener);
    }

    public static final class Reminder {
        public final String id;
        public final Instant when;

        Reminder(String id, Instant when) {
            this.id = id;
            this.when = when;
        }
    }
}
