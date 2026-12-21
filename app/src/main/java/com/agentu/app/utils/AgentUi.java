package com.agentu.app.utils;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.Toast;

import androidx.annotation.StringRes;

import com.agentu.app.R;
import com.agentu.app.data.model.DashboardSnapshot.Note.DriveState;
import com.agentu.app.data.model.DeadlineStatus;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.List;

public final class AgentUi {
    private AgentUi() {
    }

    @StringRes
    public static int automaticNotesStatus(String status) {
        switch (status) {
            case "SAVED": return R.string.automatic_notes_saved;
            case "NOTE_READY": return R.string.automatic_notes_ready;
            case "DRIVE_FAILED": return R.string.automatic_notes_drive_failed;
            case "FAILED": return R.string.automatic_notes_failed;
            case "SKIPPED": return R.string.automatic_notes_skipped;
            case "RECONNECT": return R.string.automatic_notes_reconnect;
            case "RUNNING": return R.string.automatic_notes_running;
            default: return R.string.automatic_notes_queued;
        }
    }

    public static void dropdown(AutoCompleteTextView view, List<String> options) {
        view.setSingleLine(false);
        view.setHorizontallyScrolling(false);
        view.setAdapter(new ArrayAdapter<>(view.getContext(), R.layout.row_dropdown_option, options));
    }

    public static String dateTime(Instant instant) {
        return DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
                .withZone(ZoneId.systemDefault()).format(instant);
    }

    @StringRes
    public static int statusLabel(DeadlineStatus status) {
        switch (status) {
            case OVERDUE: return R.string.overdue;
            case DUE_SOON: return R.string.due_soon;
            case PENDING: return R.string.pending;
            case SUBMITTED: return R.string.submitted;
            default: return R.string.all_statuses;
        }
    }

    @StringRes
    public static int driveLabel(DriveState state, boolean remote) {
        switch (state) {
            case DEMO_SAVED: return R.string.drive_saved;
            case SAVED: return R.string.drive_saved_live;
            case LEGACY_TEXT: return R.string.viewer_legacy_text;
            case FAILED: return remote ? R.string.drive_failed_live : R.string.drive_failed;
            default: return remote ? R.string.drive_local_live : R.string.drive_local;
        }
    }

    public static void openHttps(Context context, String url, @StringRes int unavailable) {
        Uri uri = url == null ? null : Uri.parse(url);
        if (uri == null || !"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null) {
            Toast.makeText(context, unavailable, Toast.LENGTH_SHORT).show();
            return;
        }
        Intent intent = new Intent(Intent.ACTION_VIEW, uri);
        intent.addCategory(Intent.CATEGORY_BROWSABLE);
        try {
            context.startActivity(intent);
        } catch (ActivityNotFoundException | SecurityException exception) {
            Toast.makeText(context, R.string.link_unavailable, Toast.LENGTH_SHORT).show();
        }
    }
}
