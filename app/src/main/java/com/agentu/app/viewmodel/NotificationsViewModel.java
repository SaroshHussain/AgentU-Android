package com.agentu.app.viewmodel;

import android.app.Application;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;

import com.agentu.app.R;
import com.agentu.app.data.model.DashboardSnapshot;
import com.agentu.app.data.model.DashboardSnapshot.Assignment;
import com.agentu.app.data.remote.ApiDtos.InboxEntry;
import com.agentu.app.data.remote.RemoteSession;
import com.agentu.app.notifications.NotificationInbox;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;

public final class NotificationsViewModel extends AndroidViewModel {
    public enum Kind { DEADLINE, JOB, NOTE, OVERDUE }

    public static final class Entry {
        public final String id;
        public final Kind kind;
        @Nullable public final String destinationId;
        public final String title;
        public final String body;
        public final Instant when;
        public final boolean unread;

        Entry(String id, Kind kind, @Nullable String destinationId, String title, String body,
                Instant when, boolean unread) {
            this.id = id;
            this.kind = kind;
            this.destinationId = destinationId;
            this.title = title;
            this.body = body;
            this.when = when;
            this.unread = unread;
        }
    }

    private final NotificationInbox inbox;
    private final boolean demo;
    private final RemoteSession remote;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final Runnable poll = this::refresh;
    private List<InboxEntry> remoteEntries = Collections.emptyList();
    private boolean foreground;
    private boolean loading;
    private boolean cleared;
    private final MediatorLiveData<List<Entry>> entries = new MediatorLiveData<>(Collections.emptyList());
    private final SharedPreferences.OnSharedPreferenceChangeListener changes = (preferences, key) -> update();
    private LiveData<DashboardSnapshot> dashboard;
    private DashboardSnapshot snapshot;

    public NotificationsViewModel(@NonNull Application app) {
        super(app);
        remote = RemoteSession.active();
        demo = remote == null;
        inbox = new NotificationInbox(app, remote);
        inbox.listen(changes);
    }

    public void attach(LiveData<DashboardSnapshot> source) {
        if (dashboard == source) {
            return;
        }
        if (dashboard != null) {
            entries.removeSource(dashboard);
        }
        dashboard = source;
        snapshot = source.getValue();
        if (demo) {
            entries.addSource(source, value -> {
                snapshot = value;
                update();
            });
        }
        update();
    }

    public LiveData<List<Entry>> entries() {
        return entries;
    }

    public boolean isDemo() {
        return demo;
    }

    public void setForeground(boolean visible) {
        foreground = visible;
        if (visible) {
            refresh();
        } else {
            main.removeCallbacks(poll);
        }
    }

    public void refresh() {
        main.removeCallbacks(poll);
        if (!foreground || loading || remote == null || RemoteSession.active() != remote) {
            return;
        }
        loading = true;
        io.execute(() -> {
            List<InboxEntry> fetched;
            try {
                fetched = remote.repository().notifications();
            } catch (RuntimeException failure) {
                fetched = null;
            }
            final List<InboxEntry> result = fetched;
            main.post(() -> {
                loading = false;
                if (cleared || RemoteSession.active() != remote) {
                    return;
                }
                if (result != null) {
                    remoteEntries = result;
                    update();
                }
                if (foreground) {
                    main.postDelayed(poll, 30_000);
                }
            });
        });
    }

    public void markRead(Entry entry) {
        inbox.markRead(Collections.singletonList(entry.id));
    }

    public void markAllRead() {
        List<Entry> current = entries.getValue();
        if (current != null) {
            inbox.markRead(current.stream().filter(entry -> entry.unread)
                    .map(entry -> entry.id).collect(Collectors.toList()));
        }
    }

    private void update() {
        List<Entry> result = new ArrayList<>();
        Set<String> read = inbox.readIds();
        if (demo && snapshot != null) {
            addDemoEntries(result, read, snapshot);
        }
        for (InboxEntry entry : remoteEntries) {
            if (entry == null || !"NOTES_READY".equals(entry.type) || entry.id == null
                    || entry.subjectId == null || entry.createdAt == null) {
                continue;
            }
            try {
                String id = "server:" + entry.id;
                result.add(new Entry(id, Kind.NOTE, entry.subjectId, text(R.string.automatic_notes_ready),
                        entry.message == null ? "" : entry.message, Instant.parse(entry.createdAt),
                        !entry.read && !read.contains(id)));
            } catch (DateTimeParseException invalidDate) {
                // A malformed row should not prevent the remaining notifications from appearing.
            }
        }
        for (NotificationInbox.Reminder reminder : inbox.reminders()) {
            result.add(new Entry(reminder.id, Kind.DEADLINE, null, text(R.string.reminder_channel),
                    text(R.string.assignment_reminder_body), reminder.when, !read.contains(reminder.id)));
        }
        result.sort(Comparator.comparing((Entry entry) -> entry.when).reversed());
        entries.setValue(result);
    }

    private void addDemoEntries(List<Entry> result, Set<String> read, DashboardSnapshot data) {
        Instant now = Instant.now();
        data.nextAssignment(now).ifPresent(assignment -> {
            String id = "deadline:" + assignment.id;
            Instant reminder = assignment.dueAt.minus(Duration.ofHours(24));
            result.add(new Entry(id, Kind.DEADLINE, assignment.id,
                    text(R.string.inbox_due_title, assignment.course),
                    text(R.string.inbox_due_body, assignment.title, formatDeadline(assignment)),
                    reminder.isAfter(now) ? now : reminder, !read.contains(id)));
        });
        data.recentJob().ifPresent(job -> {
            String id = "job:" + job.id;
            result.add(new Entry(id, Kind.JOB, job.id, text(R.string.inbox_job_title),
                    text(R.string.inbox_job_body, job.title, job.company, job.location),
                    job.receivedAt, !read.contains(id)));
        });
        data.notes.stream().filter(note -> note.driveState == DashboardSnapshot.Note.DriveState.DEMO_SAVED
                || note.driveState == DashboardSnapshot.Note.DriveState.SAVED)
                .max(Comparator.comparing(note -> note.createdAt)).ifPresent(note -> {
                    result.add(new Entry("note:" + note.id, Kind.NOTE, note.id, text(R.string.inbox_note_title),
                            text(R.string.inbox_note_body, note.title, note.course), note.createdAt, false));
                });
        data.assignments.stream().filter(assignment -> !assignment.submitted && assignment.dueAt != null
                        && assignment.dueAt.isBefore(now))
                .max(Comparator.comparing(assignment -> assignment.dueAt)).ifPresent(assignment -> {
                    result.add(new Entry("overdue:" + assignment.id, Kind.OVERDUE, assignment.id,
                            text(R.string.inbox_overdue_title, assignment.course),
                            text(R.string.inbox_overdue_body, assignment.title), assignment.dueAt, false));
                });
    }

    private String formatDeadline(Assignment assignment) {
        return DateTimeFormatter.ofPattern("MMM d, h:mm a", java.util.Locale.getDefault())
                .format(assignment.dueAt.atZone(ZoneId.systemDefault()));
    }

    private String text(int id, Object... args) {
        return getApplication().getString(id, args);
    }

    @Override
    protected void onCleared() {
        cleared = true;
        main.removeCallbacksAndMessages(null);
        io.shutdownNow();
        inbox.stopListening(changes);
    }
}
