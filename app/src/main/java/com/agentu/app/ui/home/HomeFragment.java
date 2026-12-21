package com.agentu.app.ui.home;

import android.content.res.ColorStateList;
import android.os.Bundle;
import android.text.format.DateUtils;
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
import com.agentu.app.data.model.DashboardSnapshot;
import com.agentu.app.data.model.DashboardSnapshot.Assignment;
import com.agentu.app.data.model.DashboardSnapshot.Job;
import com.agentu.app.data.model.DashboardSnapshot.Note;
import com.agentu.app.data.model.DeadlineStatus;
import com.agentu.app.databinding.FragmentHomeBinding;
import com.agentu.app.data.remote.RemoteSession;
import com.agentu.app.databinding.RowHomeDeadlineBinding;
import com.agentu.app.databinding.RowHomeEntryBinding;
import com.agentu.app.ui.assignments.AssignmentDetailsFragment;
import com.agentu.app.ui.jobs.JobDetailsFragment;
import com.agentu.app.ui.notes.GenerateNotesFragment;
import com.agentu.app.ui.notes.NotesFragment;
import com.agentu.app.ui.notes.NotesViewerFragment;
import com.agentu.app.utils.AgentUi;
import com.agentu.app.viewmodel.DashboardViewModel;

import java.text.NumberFormat;
import java.time.Duration;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

public final class HomeFragment extends Fragment {
    public HomeFragment() {
        super(R.layout.fragment_home);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        FragmentHomeBinding binding = FragmentHomeBinding.bind(view);
        MainActivity activity = (MainActivity) requireActivity();
        DashboardViewModel model = new ViewModelProvider(activity).get(DashboardViewModel.class);
        RemoteSession account = RemoteSession.active();
        String name = account == null ? null : account.displayName();
        String student = name == null || name.trim().isEmpty()
                ? getString(model.isRemote() ? R.string.live_student : R.string.demo_student) : name.trim();
        ZonedDateTime now = ZonedDateTime.now();
        int period = now.getHour() < 12 ? R.string.home_morning
                : now.getHour() < 18 ? R.string.home_afternoon : R.string.home_evening;
        binding.greeting.setText(getString(R.string.home_greeting,
                now.format(DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault())), getString(period), student));
        ViewCompat.setAccessibilityHeading(binding.homeHeadline, true);
        ViewCompat.setAccessibilityHeading(binding.automationHeading, true);
        action(binding.generateFromHome, () -> activity.openDetail(new GenerateNotesFragment()));
        action(binding.pendingCard, () -> activity.openTab(R.id.tab_assignments));
        action(binding.jobsCard, () -> activity.openTab(R.id.tab_jobs));
        action(binding.notesCard, () -> activity.openTab(R.id.tab_notes));
        binding.seeAssignments.setOnClickListener(button -> activity.openTab(R.id.tab_assignments));
        binding.seeJobs.setOnClickListener(button -> activity.openTab(R.id.tab_jobs));
        binding.seeNotes.setOnClickListener(button -> activity.openTab(R.id.tab_notes));
        binding.refresh.setOnClickListener(button -> model.refresh());
        model.dashboard().observe(getViewLifecycleOwner(), data -> render(binding, activity, data, model.isRemote()));
    }

    private void render(FragmentHomeBinding binding, MainActivity activity, DashboardSnapshot data, boolean remote) {
        NumberFormat number = NumberFormat.getIntegerInstance();
        ZonedDateTime now = ZonedDateTime.now();
        Instant instant = now.toInstant();
        List<Assignment> deadlines = data.assignments.stream()
                .filter(item -> !item.submitted && item.dueAt != null)
                .sorted(Comparator.comparing((Assignment item) -> item.dueAt.isBefore(instant))
                        .thenComparing(item -> item.dueAt))
                .collect(Collectors.toList());
        int dueToday = (int) deadlines.stream()
                .filter(item -> item.dueAt.atZone(now.getZone()).toLocalDate().equals(now.toLocalDate())).count();
        binding.assignmentsCount.setText(number.format(data.pendingCount()));
        binding.todayCount.setText(getResources().getQuantityString(R.plurals.home_due_today, dueToday, dueToday));
        binding.jobsCount.setText(number.format(data.jobs.size()));
        binding.notesCount.setText(number.format(data.notes.size()));
        binding.seeJobs.setText(data.jobs.isEmpty() ? getString(R.string.home_explore)
                : getResources().getQuantityString(R.plurals.home_explore_jobs, data.jobs.size(), data.jobs.size()));
        binding.lastSync.setText(data.refreshedAt == null
                ? getString(remote ? R.string.live_sync_never : R.string.sync_never)
                : getString(remote ? R.string.home_sync_live : R.string.sync_last,
                        DateUtils.getRelativeTimeSpanString(data.refreshedAt.toEpochMilli(), instant.toEpochMilli(),
                                DateUtils.MINUTE_IN_MILLIS, DateUtils.FORMAT_ABBREV_RELATIVE)));

        renderUrgent(binding, activity, data, deadlines.isEmpty() ? null : deadlines.get(0), instant);
        binding.deadlineRows.removeAllViews();
        deadlines.stream().skip(deadlines.size() > 1 ? 1 : 0).limit(2)
                .forEach(item -> addDeadline(binding.deadlineRows, activity, item, instant));
        showEmpty(binding.deadlineRows, R.string.home_no_deadlines);

        binding.inboxRows.removeAllViews();
        data.jobs.stream().sorted(Comparator.comparing((Job job) -> job.receivedAt).reversed()).limit(2)
                .forEach(job -> {
                    String detail = join(job.company, job.location);
                    if (job.email != null && !job.email.isEmpty()) {
                        detail = join(detail, getString(remote ? R.string.home_gmail_source : R.string.home_demo_email_source));
                    }
                    addEntry(binding.inboxRows, R.drawable.ic_jobs, job.title, detail, false,
                            () -> activity.openDetail(JobDetailsFragment.create(job.id)));
                });
        showEmpty(binding.inboxRows, R.string.home_no_jobs);

        binding.noteRows.removeAllViews();
        data.recentNote().ifPresent(note -> addEntry(binding.noteRows, R.drawable.ic_notes, note.title,
                join(note.course, getString(AgentUi.driveLabel(note.driveState, remote))), true,
                () -> activity.openDetail(NotesViewerFragment.create(note.id))));
        showEmpty(binding.noteRows, R.string.home_no_notes);

        binding.automationActivity.setVisibility(data.automationRuns.isEmpty() ? View.GONE : View.VISIBLE);
        binding.automationRows.removeAllViews();
        data.automationRuns.forEach(run -> addEntry(binding.automationRows, R.drawable.ic_notes, run.title,
                join(run.course, getString(AgentUi.automaticNotesStatus(run.status))), false,
                () -> activity.openDetail(run.noteId == null ? NotesFragment.course(run.courseId)
                        : NotesViewerFragment.create(run.noteId))));
    }

    private void renderUrgent(FragmentHomeBinding binding, MainActivity activity, DashboardSnapshot data,
            Assignment assignment, Instant now) {
        binding.urgentCard.setVisibility(assignment == null ? View.GONE : View.VISIBLE);
        if (assignment == null) {
            return;
        }
        binding.urgentLabel.setText(getString(R.string.home_urgent, assignment.course));
        binding.urgentTitle.setText(assignment.title);
        binding.urgentDetails.setText(getString(R.string.assignment_due, AgentUi.dateTime(assignment.dueAt)));
        binding.urgentTime.setText(timeLeft(assignment, now));
        Runnable openAssignment = () -> activity.openDetail(AssignmentDetailsFragment.create(assignment.id));
        action(binding.urgentCard, openAssignment);
        binding.viewUrgent.setOnClickListener(button -> openAssignment.run());
        Note related = data.notes.stream().filter(note -> assignment.course.equals(note.course))
                .max(Comparator.comparing(note -> note.createdAt)).orElse(null);
        binding.openUrgentNotes.setOnClickListener(button -> {
            if (related != null) {
                activity.openDetail(NotesViewerFragment.create(related.id));
            } else {
                activity.openTab(R.id.tab_notes);
            }
        });
    }

    private String timeLeft(Assignment assignment, Instant now) {
        Duration remaining = Duration.between(now, assignment.dueAt);
        if (remaining.isNegative()) {
            return getString(AgentUi.statusLabel(DeadlineStatus.OVERDUE));
        }
        if (remaining.toHours() < 1) {
            return getString(R.string.home_under_hour);
        }
        boolean days = remaining.toDays() > 0;
        int amount = (int) Math.min(Integer.MAX_VALUE, days ? remaining.toDays() : remaining.toHours());
        return getResources().getQuantityString(days ? R.plurals.home_days_left : R.plurals.home_hours_left, amount, amount);
    }

    private void addDeadline(LinearLayout parent, MainActivity activity, Assignment assignment, Instant now) {
        RowHomeDeadlineBinding row = RowHomeDeadlineBinding.inflate(getLayoutInflater(), parent, false);
        DeadlineStatus status = DeadlineStatus.forAssignment(assignment, now);
        row.deadlineTitle.setText(assignment.title);
        row.deadlineDetail.setText(join(assignment.course, AgentUi.dateTime(assignment.dueAt)));
        row.deadlineStatus.setText(AgentUi.statusLabel(status));
        boolean overdue = status == DeadlineStatus.OVERDUE;
        boolean dueSoon = status == DeadlineStatus.DUE_SOON;
        row.deadlineStatus.setBackgroundTintList(ColorStateList.valueOf(color(overdue
                ? R.color.home_red : dueSoon ? R.color.home_amber : R.color.home_sage)));
        row.deadlineStatus.setTextColor(color(overdue
                ? R.color.home_red_ink : dueSoon ? R.color.home_amber_ink : R.color.home_forest));
        action(row.getRoot(), () -> activity.openDetail(AssignmentDetailsFragment.create(assignment.id)));
        parent.addView(row.getRoot());
    }

    private void addEntry(LinearLayout parent, int icon, String title, String detail, boolean note, Runnable click) {
        RowHomeEntryBinding row = RowHomeEntryBinding.inflate(getLayoutInflater(), parent, false);
        row.entryIcon.setImageResource(icon);
        row.entryTitle.setText(title);
        row.entryDetail.setText(detail);
        if (note) {
            row.getRoot().setCardBackgroundColor(color(R.color.home_sage));
            row.entryIcon.setBackgroundTintList(ColorStateList.valueOf(color(R.color.home_pale)));
        }
        action(row.getRoot(), click);
        parent.addView(row.getRoot());
    }

    private void showEmpty(LinearLayout parent, int message) {
        if (parent.getChildCount() == 0) {
            TextView label = new TextView(requireContext());
            label.setTextAppearance(R.style.AgentU_Home_Meta);
            label.setText(message);
            parent.addView(label);
        }
    }

    private String join(String first, String second) {
        return second == null || second.isEmpty() ? first
                : first == null || first.isEmpty() ? second : getString(R.string.preview_detail, first, second);
    }

    private void action(View view, Runnable click) {
        view.setOnClickListener(button -> click.run());
        view.setFocusable(true);
    }

    private int color(int id) {
        return ContextCompat.getColor(requireContext(), id);
    }
}
