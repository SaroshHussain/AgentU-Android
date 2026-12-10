package com.agentu.app.ui.notes;

import android.os.Bundle;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.agentu.app.R;
import com.agentu.app.data.model.DashboardSnapshot.Note;
import com.agentu.app.data.model.DashboardSnapshot.Note.DriveState;
import com.agentu.app.databinding.FragmentAgentDetailBinding;
import com.agentu.app.ui.main.AgentDetails;
import com.agentu.app.utils.AgentUi;
import com.agentu.app.viewmodel.DashboardViewModel;


public final class NotesViewerFragment extends Fragment {
    public NotesViewerFragment() {
        super(R.layout.fragment_agent_detail);
    }

    public static NotesViewerFragment create(String id) {
        return AgentDetails.arguments(new NotesViewerFragment(), id);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedState) {
        FragmentAgentDetailBinding binding = AgentDetails.bind(this, view, R.string.notes_viewer);
        DashboardViewModel model = new ViewModelProvider(requireActivity()).get(DashboardViewModel.class);
        model.dashboard().observe(getViewLifecycleOwner(), data -> {
            Note note = data.notes.stream().filter(item -> item.id.equals(AgentDetails.id(this))).findFirst().orElse(null);
            if (note == null) {
                AgentDetails.showMissing(binding);
                return;
            }
            binding.title.setText(note.title);
            binding.subtitle.setText(getString(R.string.preview_detail, note.course, note.sourceFile));
            binding.status.setText(getString(R.string.preview_detail, getString(AgentUi.driveLabel(note.driveState, model.isRemote())),
                    getString(R.string.note_date, AgentUi.dateTime(note.createdAt))));
            AgentDetails.setSection(binding.heading1, binding.section1, R.string.overview, note.content.overview);
            AgentDetails.setSection(binding.heading2, binding.section2, R.string.concepts, note.content.concepts);
            AgentDetails.setSection(binding.heading3, binding.section3, R.string.definitions, note.content.definitions);
            AgentDetails.setSection(binding.heading4, binding.section4, R.string.example, note.content.example);
            AgentDetails.setSection(binding.heading5, binding.section5, R.string.note_summary, note.content.summary);
            binding.primaryAction.setText(R.string.open_drive);
            binding.primaryAction.setVisibility(note.driveUrl == null ? View.GONE : View.VISIBLE);
            binding.primaryAction.setOnClickListener(button ->
                    AgentUi.openHttps(requireContext(), note.driveUrl, R.string.drive_unavailable));
            binding.secondaryAction.setText(R.string.retry_drive);
            binding.secondaryAction.setVisibility(note.driveState == DriveState.FAILED ? View.VISIBLE : View.GONE);
            binding.secondaryAction.setOnClickListener(button -> model.retryDriveSave(note.id));
        });
    }
}
