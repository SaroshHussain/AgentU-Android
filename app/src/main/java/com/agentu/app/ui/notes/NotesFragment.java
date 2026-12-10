package com.agentu.app.ui.notes;

import android.os.Bundle;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.agentu.app.MainActivity;
import com.agentu.app.R;
import com.agentu.app.adapter.NotesAdapter;
import com.agentu.app.data.model.DashboardSnapshot;
import com.agentu.app.databinding.FragmentAgentListBinding;
import com.agentu.app.ui.main.AgentListFragment;
import com.agentu.app.viewmodel.DashboardViewModel;
import com.agentu.app.data.model.DashboardSnapshot.Note;
import com.agentu.app.utils.AgentFilters;

import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

public final class NotesFragment extends AgentListFragment<NotesAdapter> {
    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedState) {
        bind(view, R.string.study_notes, R.string.demo_notes_summary, R.string.notes_search, R.string.no_notes,
                true, false, () -> ((MainActivity) requireActivity()).openDetail(new GenerateNotesFragment()));
    }

    @Override
    protected DashboardViewModel.Filters filters(DashboardViewModel model) {
        return model.noteFilters;
    }

    @Override
    protected NotesAdapter createAdapter(MainActivity activity, DashboardViewModel model) {
        return new NotesAdapter(id -> activity.openDetail(NotesViewerFragment.create(id)), model.isRemote());
    }

    @Override
    protected void render(FragmentAgentListBinding binding, NotesAdapter adapter, DashboardSnapshot data,
            DashboardViewModel.Filters filters) {
        List<Note> notes = data.notes.stream()
                .filter(note -> AgentFilters.matchesCourse(filters.course, note.course)
                        && AgentFilters.containsQuery(filters.query, note.title, note.sourceFile, note.course))
                .sorted(Comparator.comparing((Note note) -> note.createdAt).reversed())
                .collect(Collectors.toList());
        adapter.submitList(notes);
        showEmpty(binding, notes.isEmpty());
    }
}
