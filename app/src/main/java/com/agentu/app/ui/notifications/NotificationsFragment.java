package com.agentu.app.ui.notifications;

import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.agentu.app.MainActivity;
import com.agentu.app.R;
import com.agentu.app.databinding.FragmentNotificationsBinding;
import com.agentu.app.databinding.RowInboxNotificationBinding;
import com.agentu.app.ui.assignments.AssignmentDetailsFragment;
import com.agentu.app.ui.jobs.JobDetailsFragment;
import com.agentu.app.ui.notes.NotesViewerFragment;
import com.agentu.app.viewmodel.NotificationsViewModel;
import com.agentu.app.viewmodel.NotificationsViewModel.Entry;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

public final class NotificationsFragment extends Fragment {
    public NotificationsFragment() {
        super(R.layout.fragment_notifications);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        FragmentNotificationsBinding binding = FragmentNotificationsBinding.bind(view);
        MainActivity activity = (MainActivity) requireActivity();
        NotificationsViewModel model = new ViewModelProvider(activity).get(NotificationsViewModel.class);
        ViewCompat.setAccessibilityHeading(binding.inboxTitle, true);
        binding.inboxBack.setOnClickListener(button -> activity.getOnBackPressedDispatcher().onBackPressed());
        binding.markAllRead.setOnClickListener(button -> model.markAllRead());
        model.entries().observe(getViewLifecycleOwner(), entries -> render(binding, activity, model, entries));
    }

    private void render(FragmentNotificationsBinding binding, MainActivity activity,
            NotificationsViewModel model, List<Entry> entries) {
        binding.inboxEntries.removeAllViews();
        binding.inboxEmpty.setVisibility(entries.isEmpty() ? View.VISIBLE : View.GONE);
        binding.demoLabel.setVisibility(model.isDemo() && !entries.isEmpty() ? View.VISIBLE : View.GONE);
        binding.markAllRead.setEnabled(entries.stream().anyMatch(entry -> entry.unread));
        LocalDate today = LocalDate.now();
        LocalDate yesterday = today.minusDays(1);
        LocalDate lastDate = null;
        for (Entry entry : entries) {
            ZonedDateTime localTime = entry.when.atZone(ZoneId.systemDefault());
            LocalDate date = localTime.toLocalDate();
            if (!date.equals(lastDate)) {
                String day = DateTimeFormatter.ofPattern(date.getYear() == today.getYear() ? "MMM d" : "MMM d, yyyy",
                        Locale.getDefault()).format(date);
                String heading = date.equals(today) ? getString(R.string.inbox_today, day)
                        : date.equals(yesterday) ? getString(R.string.inbox_yesterday, day) : day;
                addHeading(binding.inboxEntries, heading, lastDate != null);
                lastDate = date;
            }
            String time = android.text.format.DateFormat.getTimeFormat(requireContext())
                    .format(java.util.Date.from(entry.when));
            addCard(binding.inboxEntries, activity, model, entry,
                    date.equals(yesterday) ? getString(R.string.inbox_yesterday_time, time) : time);
        }
    }

    private void addHeading(LinearLayout container, String title, boolean nextGroup) {
        TextView heading = new TextView(requireContext());
        heading.setTextAppearance(R.style.AgentU_Home_Badge);
        heading.setAllCaps(true);
        heading.setText(title);
        ViewCompat.setAccessibilityHeading(heading, true);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        int gap = getResources().getDimensionPixelSize(R.dimen.home_gap);
        params.topMargin = nextGroup ? gap + gap : 0;
        params.bottomMargin = gap;
        container.addView(heading, params);
    }

    private void addCard(LinearLayout container, MainActivity activity, NotificationsViewModel model,
            Entry entry, String time) {
        RowInboxNotificationBinding row = RowInboxNotificationBinding.inflate(getLayoutInflater(), container, false);
        row.notificationTitle.setText(entry.title);
        row.notificationBody.setText(entry.body);
        row.notificationTime.setText(time);
        row.unreadDot.setVisibility(entry.unread ? View.VISIBLE : View.INVISIBLE);
        row.getRoot().setCardBackgroundColor(color(entry.unread ? R.color.home_sage : android.R.color.white));
        row.getRoot().setStrokeColor(color(entry.unread ? R.color.inbox_unread_border : R.color.home_border));
        ViewCompat.setStateDescription(row.getRoot(), entry.unread ? getString(R.string.inbox_unread) : null);
        switch (entry.kind) {
            case JOB:
                setIcon(row, R.drawable.ic_jobs, R.drawable.bg_inbox_job, R.color.home_forest);
                break;
            case NOTE:
                setIcon(row, R.drawable.ic_inbox_cloud, R.drawable.bg_inbox_note, R.color.home_forest);
                break;
            case OVERDUE:
                setIcon(row, R.drawable.ic_inbox_overdue, R.drawable.bg_inbox_overdue, R.color.home_red_ink);
                break;
            case DEADLINE:
                setIcon(row, R.drawable.ic_inbox_clock, R.drawable.bg_inbox_deadline, R.color.inbox_amber_icon);
                break;
        }
        row.getRoot().setOnClickListener(view -> {
            model.markRead(entry);
            if (entry.destinationId != null) {
                Fragment detail;
                switch (entry.kind) {
                    case JOB:
                        detail = JobDetailsFragment.create(entry.destinationId);
                        break;
                    case NOTE:
                        detail = NotesViewerFragment.create(entry.destinationId);
                        break;
                    default:
                        detail = AssignmentDetailsFragment.create(entry.destinationId);
                        break;
                }
                activity.openDetail(detail);
            }
        });
        container.addView(row.getRoot());
    }

    private void setIcon(RowInboxNotificationBinding row, int icon, int background, int tint) {
        row.notificationIcon.setImageResource(icon);
        row.notificationIcon.setBackgroundResource(background);
        row.notificationIcon.setImageTintList(ColorStateList.valueOf(color(tint)));
    }

    private int color(int resource) {
        return ContextCompat.getColor(requireContext(), resource);
    }
}
