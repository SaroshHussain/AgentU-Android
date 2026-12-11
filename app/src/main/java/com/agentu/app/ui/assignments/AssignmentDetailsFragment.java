package com.agentu.app.ui.assignments;

import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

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
import com.agentu.app.data.model.DashboardSnapshot.Note;
import com.agentu.app.data.model.DeadlineStatus;
import com.agentu.app.data.model.LectureMaterial;
import com.agentu.app.databinding.FragmentAssignmentDetailsBinding;
import com.agentu.app.databinding.RowAssignmentMaterialBinding;
import com.agentu.app.ui.main.AgentDetails;
import com.agentu.app.ui.notes.GenerateNotesFragment;
import com.agentu.app.ui.notes.NotesViewerFragment;
import com.agentu.app.utils.AgentUi;
import com.agentu.app.viewmodel.DashboardViewModel;

import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

public final class AssignmentDetailsFragment extends Fragment {
    private static final String CLASSROOM_HOME = "https://classroom.google.com/";

    public AssignmentDetailsFragment() {
        super(R.layout.fragment_assignment_details);
    }

    public static AssignmentDetailsFragment create(String id) {
        return AgentDetails.arguments(new AssignmentDetailsFragment(), id);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedState) {
        MainActivity activity = (MainActivity) requireActivity();
        DashboardViewModel model = new ViewModelProvider(activity).get(DashboardViewModel.class);
        FragmentAssignmentDetailsBinding binding = FragmentAssignmentDetailsBinding.bind(view);
        ViewCompat.setAccessibilityHeading(binding.detailHeading, true);
        ViewCompat.setAccessibilityHeading(binding.detailTitle, true);
        binding.detailBack.setOnClickListener(button -> activity.getOnBackPressedDispatcher().onBackPressed());
        model.dashboard().observe(getViewLifecycleOwner(), snapshot -> render(binding, activity, model, snapshot));
    }

    private void render(FragmentAssignmentDetailsBinding binding, MainActivity activity,
            DashboardViewModel model, DashboardSnapshot snapshot) {
        String assignmentId = AgentDetails.id(this);
        Assignment assignment = snapshot.assignments.stream().filter(item -> item.id.equals(assignmentId))
                .findFirst().orElse(null);
        boolean available = assignment != null;
        binding.missingAssignment.setVisibility(available ? View.GONE : View.VISIBLE);
        binding.assignmentBody.setVisibility(available ? View.VISIBLE : View.GONE);
        binding.generateStudyNotes.setEnabled(available);
        binding.openClassroom.setEnabled(available);
        if (!available) {
            return;
        }

        Instant now = Instant.now();
        DeadlineStatus status = DeadlineStatus.forAssignment(assignment, now);
        binding.detailCourse.setText(assignment.course);
        binding.detailTitle.setText(assignment.title);
        binding.detailDeadline.setText(assignment.dueAt == null ? getString(R.string.no_deadline)
                : AgentUi.dateTime(assignment.dueAt));
        binding.detailRemaining.setText(remainingTime(assignment, status, now));
        setStatus(binding, status);

        List<LectureMaterial> courseMaterials = model.materials().stream()
                .filter(material -> assignment.course.equals(material.course))
                .collect(Collectors.toList());
        binding.materialsInfo.setText(courseMaterials.isEmpty() ? R.string.detail_materials_empty
                : R.string.detail_course_materials_info);
        binding.materialRows.removeAllViews();
        for (LectureMaterial material : courseMaterials) {
            addMaterial(binding, material);
        }

        Note related = snapshot.notes.stream().filter(note -> assignment.course.equals(note.course))
                .max(Comparator.comparing(note -> note.createdAt)).orElse(null);
        binding.viewExistingNote.setVisibility(related == null ? View.GONE : View.VISIBLE);
        binding.viewExistingNote.setOnClickListener(related == null ? null
                : button -> activity.openDetail(NotesViewerFragment.create(related.id)));

        binding.generateStudyNotes.setOnClickListener(button -> {
            if (courseMaterials.stream().noneMatch(LectureMaterial::isSupported)) {
                Toast.makeText(requireContext(), R.string.detail_no_supported_materials, Toast.LENGTH_SHORT).show();
                return;
            }
            activity.openDetail(new GenerateNotesFragment());
        });
        binding.openClassroom.setOnClickListener(button -> {
            Toast.makeText(requireContext(), R.string.detail_classroom_home, Toast.LENGTH_SHORT).show();
            AgentUi.openHttps(requireContext(), CLASSROOM_HOME, R.string.detail_classroom_unavailable);
        });
    }

    private void setStatus(FragmentAssignmentDetailsBinding binding, DeadlineStatus status) {
        boolean overdue = status == DeadlineStatus.OVERDUE;
        boolean submitted = status == DeadlineStatus.SUBMITTED;
        int background = overdue ? R.color.home_red : submitted ? R.color.home_sage : R.color.home_amber;
        int foreground = overdue ? R.color.home_red_ink : submitted ? R.color.home_forest : R.color.home_amber_ink;
        binding.detailStatus.setText(AgentUi.statusLabel(status));
        binding.detailStatus.setBackgroundTintList(ColorStateList.valueOf(color(background)));
        binding.detailStatus.setTextColor(color(foreground));
        binding.detailRemaining.setTextColor(color(foreground));
    }

    private String remainingTime(Assignment assignment, DeadlineStatus status, Instant now) {
        if (status == DeadlineStatus.SUBMITTED || status == DeadlineStatus.OVERDUE) {
            return getString(AgentUi.statusLabel(status));
        }
        if (assignment.dueAt == null) {
            return getString(R.string.no_deadline);
        }
        Duration remaining = Duration.between(now, assignment.dueAt);
        long minutes = remaining.toMinutes();
        if (minutes == 0) {
            return getString(R.string.detail_due_now);
        }
        if (remaining.toDays() > 0) {
            int days = (int) Math.min(Integer.MAX_VALUE, remaining.toDays());
            return getResources().getQuantityString(R.plurals.home_days_left, days, days);
        }
        if (remaining.toHours() > 0) {
            return getString(R.string.detail_hours_minutes, remaining.toHours(), minutes % 60);
        }
        int count = (int) minutes;
        return getResources().getQuantityString(R.plurals.detail_minutes, count, count);
    }

    private void addMaterial(FragmentAssignmentDetailsBinding binding, LectureMaterial material) {
        RowAssignmentMaterialBinding row = RowAssignmentMaterialBinding.inflate(getLayoutInflater(), binding.materialRows, false);
        String type = material.type == null ? "" : material.type;
        String normalized = type.toLowerCase(Locale.ROOT);
        String file = material.file.toLowerCase(Locale.ROOT);
        boolean pdf = normalized.equals("pdf") || normalized.equals("application/pdf") || file.endsWith(".pdf");
        boolean video = normalized.startsWith("video") || file.endsWith(".mp4") || file.endsWith(".webm");
        row.materialIcon.setImageResource(video ? R.drawable.ic_assignment_video
                : pdf ? R.drawable.ic_assignment_pdf : R.drawable.ic_notes);
        row.materialIcon.setBackgroundTintList(ColorStateList.valueOf(color(pdf ? R.color.home_red : R.color.home_sage)));
        row.materialIcon.setImageTintList(ColorStateList.valueOf(color(pdf ? R.color.home_red_ink : R.color.home_forest)));
        row.materialName.setText(material.file);
        row.materialType.setText(video ? getString(R.string.detail_format_video)
                : type.isEmpty() ? getString(R.string.detail_format_file) : type);
        binding.materialRows.addView(row.getRoot());
    }

    private int color(int id) {
        return ContextCompat.getColor(requireContext(), id);
    }
}
