package com.agentu.app.ui.assignments;

import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.agentu.app.MainActivity;
import com.agentu.app.R;
import com.agentu.app.data.model.AssignmentDetails;
import com.agentu.app.data.model.AssignmentDetails.Attachment;
import com.agentu.app.data.model.DashboardSnapshot;
import com.agentu.app.data.model.DashboardSnapshot.Assignment;
import com.agentu.app.data.model.DeadlineStatus;
import com.agentu.app.data.remote.RemoteSession;
import com.agentu.app.databinding.FragmentAssignmentDetailsBinding;
import com.agentu.app.databinding.RowAssignmentMaterialBinding;
import com.agentu.app.ui.main.AgentDetails;
import com.agentu.app.utils.AgentUi;
import com.agentu.app.viewmodel.AssignmentDetailsViewModel;
import com.agentu.app.viewmodel.AssignmentDetailsViewModel.DetailState;
import com.agentu.app.viewmodel.AssignmentDetailsViewModel.SolutionState;
import com.agentu.app.viewmodel.DashboardViewModel;

import java.time.Duration;
import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public final class AssignmentDetailsFragment extends Fragment {
    private static final String CLASSROOM_HOME = "https://classroom.google.com/";
    private AssignmentDetailsViewModel detailsModel;
    private final ActivityResultLauncher<String> saveDocument = registerForActivityResult(
            new ActivityResultContracts.CreateDocument(AssignmentDetails.SOLUTION_MIME), uri -> {
                if (uri != null && detailsModel != null) {
                    detailsModel.saveSolution(uri);
                }
            });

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
        detailsModel = new ViewModelProvider(this).get(AssignmentDetailsViewModel.class);
        detailsModel.connect(RemoteSession.active(), AgentDetails.id(this));
        FragmentAssignmentDetailsBinding binding = FragmentAssignmentDetailsBinding.bind(view);
        ViewCompat.setAccessibilityHeading(binding.detailHeading, true);
        ViewCompat.setAccessibilityHeading(binding.detailTitle, true);
        binding.detailBack.setOnClickListener(button -> activity.getOnBackPressedDispatcher().onBackPressed());
        binding.retryDetails.setOnClickListener(button -> detailsModel.retryDetails());
        binding.generateSolution.setOnClickListener(button -> detailsModel.generateOrSave());
        binding.openClassroom.setOnClickListener(button -> openClassroom(detailsModel.details().getValue()));
        model.dashboard().observe(getViewLifecycleOwner(), snapshot -> renderAssignment(binding, snapshot));
        detailsModel.details().observe(getViewLifecycleOwner(), details -> renderAttachments(binding));
        detailsModel.detailState().observe(getViewLifecycleOwner(), state -> renderAttachments(binding));
        detailsModel.solution().observe(getViewLifecycleOwner(), state -> renderSolution(binding, state));
        detailsModel.saveRequested().observe(getViewLifecycleOwner(), requested -> {
            if (Boolean.TRUE.equals(requested)) {
                detailsModel.consumeSaveRequest();
                saveDocument.launch("assignment-solution.docx");
            }
        });
    }

    private void renderAssignment(FragmentAssignmentDetailsBinding binding, DashboardSnapshot snapshot) {
        String assignmentId = AgentDetails.id(this);
        Assignment assignment = snapshot.assignments.stream().filter(item -> item.id.equals(assignmentId))
                .findFirst().orElse(null);
        boolean available = assignment != null;
        binding.missingAssignment.setVisibility(available ? View.GONE : View.VISIBLE);
        binding.assignmentBody.setVisibility(available ? View.VISIBLE : View.GONE);
        binding.detailFooter.setVisibility(available ? View.VISIBLE : View.GONE);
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
    }

    private void renderAttachments(FragmentAssignmentDetailsBinding binding) {
        AssignmentDetails details = detailsModel.details().getValue();
        DetailState state = detailsModel.detailState().getValue();
        String instructions = details == null ? null : details.instructions;
        String attachmentText = details == null ? null : details.attachmentText;
        if (attachmentText != null && !attachmentText.trim().isEmpty()) {
            instructions = instructions == null || instructions.trim().isEmpty()
                    ? attachmentText : instructions + "\n\n" + attachmentText;
        }
        binding.detailInstructions.setText(instructions == null || instructions.trim().isEmpty()
                ? getString(state == DetailState.LOADING ? R.string.detail_loading : R.string.detail_instructions_unavailable)
                : instructions);

        List<Attachment> attachments = details == null ? Collections.emptyList() : details.attachments;
        binding.materialsInfo.setVisibility(attachments.isEmpty() ? View.VISIBLE : View.GONE);
        binding.materialsInfo.setText(state == DetailState.LOADING ? R.string.detail_loading
                : state == DetailState.FAILED ? R.string.detail_attachments_error : R.string.detail_materials_empty);
        binding.retryDetails.setVisibility(state == DetailState.FAILED ? View.VISIBLE : View.GONE);
        binding.materialRows.removeAllViews();
        attachments.forEach(attachment -> addMaterial(binding, attachment));
        renderSolution(binding, detailsModel.solution().getValue());
    }

    private void renderSolution(FragmentAssignmentDetailsBinding binding, SolutionState state) {
        DetailState detailState = detailsModel.detailState().getValue();
        boolean demo = detailState == DetailState.DEMO;
        binding.generateSolution.setEnabled(!demo && state != SolutionState.GENERATING && state != SolutionState.SAVING);
        binding.solutionProgress.setVisibility(state == SolutionState.GENERATING || state == SolutionState.SAVING
                ? View.VISIBLE : View.GONE);
        int button = R.string.detail_generate_solution;
        int message = demo ? R.string.detail_solution_live_only : 0;
        if (state != null && !demo) {
            switch (state) {
                case GENERATING:
                    button = R.string.detail_solution_generating;
                    break;
                case SAVING:
                    button = R.string.detail_solution_saving;
                    break;
                case READY:
                    button = R.string.detail_solution_save;
                    break;
                case SAVED:
                    button = R.string.detail_solution_save;
                    message = R.string.detail_solution_saved;
                    break;
                case SAVE_FAILED:
                    button = R.string.detail_solution_save;
                    message = R.string.detail_solution_save_error;
                    break;
                case FAILED:
                    message = R.string.detail_solution_error;
                    break;
                case CHECK_LATER:
                    button = R.string.detail_solution_check;
                    message = R.string.detail_solution_in_background;
                    break;
                case IDLE:
                    break;
            }
        }
        binding.generateSolution.setText(button);
        binding.solutionStatus.setVisibility(message == 0 ? View.GONE : View.VISIBLE);
        if (message != 0) {
            binding.solutionStatus.setText(message);
        }
    }

    private void openClassroom(@Nullable AssignmentDetails details) {
        String url = details == null ? null : details.classroomUrl;
        if (url == null || url.trim().isEmpty()) {
            Toast.makeText(requireContext(), R.string.detail_classroom_home, Toast.LENGTH_SHORT).show();
            url = CLASSROOM_HOME;
        }
        AgentUi.openHttps(requireContext(), url, R.string.detail_classroom_unavailable);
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

    private void addMaterial(FragmentAssignmentDetailsBinding binding, Attachment material) {
        RowAssignmentMaterialBinding row = RowAssignmentMaterialBinding.inflate(getLayoutInflater(), binding.materialRows, false);
        String type = material.contentType == null ? "" : material.contentType;
        String normalized = type.toLowerCase(Locale.ROOT);
        String name = material.title == null || material.title.trim().isEmpty()
                ? getString(R.string.detail_format_file) : material.title;
        String file = name.toLowerCase(Locale.ROOT);
        boolean pdf = normalized.equals("pdf") || normalized.equals("application/pdf") || file.endsWith(".pdf");
        boolean video = normalized.equals("youtubevideo") || normalized.startsWith("video") || file.endsWith(".mp4") || file.endsWith(".webm");
        row.materialIcon.setImageResource(video ? R.drawable.ic_assignment_video
                : pdf ? R.drawable.ic_assignment_pdf : R.drawable.ic_notes);
        row.materialIcon.setBackgroundTintList(ColorStateList.valueOf(color(pdf ? R.color.home_red : R.color.home_sage)));
        row.materialIcon.setImageTintList(ColorStateList.valueOf(color(pdf ? R.color.home_red_ink : R.color.home_forest)));
        row.materialName.setText(name);
        row.materialType.setText(video ? R.string.detail_format_video : pdf ? R.string.detail_format_pdf
                : normalized.equals("link") ? R.string.detail_format_link
                : normalized.equals("form") ? R.string.detail_format_form : R.string.detail_format_file);
        if (material.url != null && material.url.startsWith("https://")) {
            row.getRoot().setOnClickListener(button ->
                    AgentUi.openHttps(requireContext(), material.url, R.string.detail_attachment_unavailable));
            row.getRoot().setFocusable(true);
        }
        binding.materialRows.addView(row.getRoot());
    }

    private int color(int id) {
        return ContextCompat.getColor(requireContext(), id);
    }
}
