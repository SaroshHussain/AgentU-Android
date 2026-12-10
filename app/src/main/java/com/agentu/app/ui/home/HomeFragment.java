package com.agentu.app.ui.home;

import android.os.Bundle;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.ViewCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.agentu.app.MainActivity;
import com.agentu.app.R;
import com.agentu.app.data.model.DashboardSnapshot;
import com.agentu.app.databinding.FragmentHomeBinding;
import com.agentu.app.databinding.RowPreviewBinding;
import com.agentu.app.ui.jobs.JobDetailsFragment;
import com.agentu.app.ui.notes.NotesViewerFragment;
import com.agentu.app.utils.AgentRows;
import com.agentu.app.viewmodel.DashboardViewModel;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.text.NumberFormat;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;

public final class HomeFragment extends Fragment {
    public HomeFragment() {
        super(R.layout.fragment_home);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        FragmentHomeBinding binding = FragmentHomeBinding.bind(view);
        ViewCompat.setAccessibilityHeading(binding.greeting, true);
        ViewCompat.setAccessibilityHeading(binding.yourAgents, true);
        ViewCompat.setAccessibilityHeading(binding.recentActivity, true);
        MainActivity activity = (MainActivity) requireActivity();
        DashboardViewModel model = new ViewModelProvider(activity).get(DashboardViewModel.class);
        if (model.isRemote()) {
            binding.syncHeading.setText(R.string.live_workspace);
            binding.syncSubtitle.setText(R.string.live_workspace_caption);
        }
        int student = model.isRemote() ? R.string.live_student : R.string.demo_student;
        binding.greeting.setText(getString(R.string.hello, getString(student)));
        binding.today.setText(LocalDate.now().format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL)));
        binding.notifications.setOnClickListener(button -> activity.openReminderSettings());
        binding.profile.setOnClickListener(button -> new MaterialAlertDialogBuilder(requireContext())
                .setTitle(student).setMessage(model.isRemote() ? R.string.live_workspace : R.string.sync_title)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.sign_out, (dialog, which) -> activity.signOut())
                .show());
        binding.refresh.setOnClickListener(button -> model.refresh());

        AgentRows.bind(binding.jobs, R.drawable.ic_jobs, R.string.jobs_agent, R.string.jobs_description,
                card -> activity.openTab(R.id.tab_jobs));
        AgentRows.bind(binding.assignments, R.drawable.ic_assignments, R.string.assignments_agent,
                R.string.assignments_description, card -> activity.openTab(R.id.tab_assignments));
        AgentRows.bind(binding.notes, R.drawable.ic_notes, R.string.study_notes, R.string.notes_description,
                card -> activity.openTab(R.id.tab_notes));

        model.dashboard().observe(getViewLifecycleOwner(), data -> render(binding, activity, data, model.isRemote()));
    }

    private void render(FragmentHomeBinding binding, MainActivity activity, DashboardSnapshot data, boolean remote) {
        NumberFormat number = NumberFormat.getIntegerInstance();
        binding.jobsCount.setText(number.format(data.jobs.size()));
        binding.assignmentsCount.setText(number.format(data.pendingCount()));
        binding.notesCount.setText(number.format(data.notes.size()));
        DateTimeFormatter dateTime = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
                .withZone(ZoneId.systemDefault());
        binding.lastSync.setText(data.refreshedAt == null ? getString(remote ? R.string.live_sync_never : R.string.sync_never)
                : getString(remote ? R.string.live_sync_status : R.string.sync_last, dateTime.format(data.refreshedAt)));

        DashboardSnapshot.Assignment assignment = data.nextAssignment(Instant.now()).orElse(null);
        DashboardSnapshot.Job job = data.recentJob().orElse(null);
        DashboardSnapshot.Note note = data.recentNote().orElse(null);
        preview(binding.upcoming, R.string.upcoming_assignment,
                assignment == null ? null : assignment.title,
                assignment == null ? "" : detail(assignment.course, getString(R.string.assignment_due,
                        dateTime.format(assignment.dueAt))), () -> activity.openTab(R.id.tab_assignments));
        preview(binding.recentJob, R.string.recent_job, job == null ? null : job.title,
                job == null ? "" : detail(job.company, job.location), () -> activity.openDetail(JobDetailsFragment.create(job.id)));
        preview(binding.recentNote, R.string.recent_note, note == null ? null : note.title,
                note == null ? "" : detail(note.course, note.sourceFile), () -> activity.openDetail(NotesViewerFragment.create(note.id)));
    }

    private String detail(String first, String second) {
        return getString(R.string.preview_detail, first, second);
    }

    private void preview(RowPreviewBinding row, int label, String title, String subtitle, Runnable onClick) {
        row.label.setText(label);
        row.previewTitle.setText(title == null ? getString(R.string.no_preview) : title);
        row.previewSubtitle.setText(subtitle);
        row.previewSubtitle.setVisibility(title == null ? View.GONE : View.VISIBLE);
        row.getRoot().setOnClickListener(title == null ? null : view -> onClick.run());
        row.getRoot().setClickable(title != null);
        row.getRoot().setFocusable(title != null);
    }
}
