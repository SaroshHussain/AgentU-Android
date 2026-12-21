package com.agentu.app.ui.notes;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.ViewCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.agentu.app.MainActivity;
import com.agentu.app.R;
import com.agentu.app.data.model.DashboardSnapshot;
import com.agentu.app.data.model.DashboardSnapshot.Note;
import com.agentu.app.data.model.LectureMaterial;
import com.agentu.app.databinding.FragmentNotesLibraryBinding;
import com.agentu.app.databinding.RowLibraryNoteBinding;
import com.agentu.app.utils.AgentFilters;
import com.agentu.app.utils.AgentUi;
import com.agentu.app.viewmodel.AutomaticNotesViewModel;
import com.agentu.app.viewmodel.DashboardViewModel;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Objects;

public final class NotesFragment extends Fragment {
    private static final String COURSE = "course";
    private static final String LECTURE = "lecture";

    private String courseId;
    private String lectureKey;
    private String query = "";
    private boolean requestedGeneration;

    public NotesFragment() {
        super(R.layout.fragment_notes_library);
    }

    public static NotesFragment course(String courseId) {
        return folder(courseId, null);
    }

    private static NotesFragment folder(String course, @Nullable String lecture) {
        NotesFragment fragment = new NotesFragment();
        Bundle args = new Bundle();
        args.putString(COURSE, course);
        args.putString(LECTURE, lecture);
        fragment.setArguments(args);
        return fragment;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedState) {
        var binding = FragmentNotesLibraryBinding.bind(view);
        var activity = (MainActivity) requireActivity();
        var model = new ViewModelProvider(activity).get(DashboardViewModel.class);
        if (getArguments() != null) {
            courseId = getArguments().getString(COURSE);
            lectureKey = getArguments().getString(LECTURE);
        }
        ViewCompat.setAccessibilityHeading(binding.libraryHeading, true);
        binding.folderSync.setVisibility(model.isRemote() ? View.VISIBLE : View.GONE);
        binding.folderSync.setText(courseId == null ? R.string.library_sync_classroom : R.string.library_refresh_notes);
        AutomaticNotesViewModel automation = model.isRemote() && courseId != null && lectureKey == null
                ? new ViewModelProvider(this).get(AutomaticNotesViewModel.class) : null;
        if (automation != null) {
            binding.automaticNotesPanel.setVisibility(View.VISIBLE);
            binding.automaticNotesSwitch.setEnabled(false);
            automation.state().observe(getViewLifecycleOwner(),
                    state -> renderAutomaticNotes(binding, activity, model, automation, state));
            automation.load(courseId);
        }
        binding.folderSync.setOnClickListener(button -> {
            if (courseId == null) {
                model.refresh();
            } else {
                model.reloadSnapshot();
                if (automation != null) {
                    automation.load(courseId);
                }
            }
        });
        binding.createNote.setVisibility(courseId == null ? View.VISIBLE : View.GONE);
        binding.createNote.setOnClickListener(button -> activity.openDetail(new GenerateNotesFragment()));

        Runnable render = () -> render(binding, activity, model, model.dashboard().getValue());
        binding.search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence text, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence text, int start, int before, int count) {
                query = text.toString();
                render.run();
            }
            @Override public void afterTextChanged(Editable text) {}
        });
        model.dashboard().observe(getViewLifecycleOwner(), value -> render.run());
        model.generation().observe(getViewLifecycleOwner(), value -> render.run());
        model.cacheState().observe(getViewLifecycleOwner(), value -> render.run());
        render.run();
    }

    private void renderAutomaticNotes(FragmentNotesLibraryBinding binding, MainActivity activity,
            DashboardViewModel dashboard, AutomaticNotesViewModel automation, AutomaticNotesViewModel.State state) {
        var data = state.data;
        binding.automaticNotesSwitch.setOnCheckedChangeListener(null);
        binding.automaticNotesSwitch.setChecked(data != null && data.enabled);
        binding.automaticNotesSwitch.setEnabled(data != null && !state.loading);
        binding.automaticNotesSwitch.setOnCheckedChangeListener(
                (button, checked) -> automation.setEnabled(courseId, checked));
        binding.automaticNotesStatus.setText(state.loading ? R.string.automatic_notes_loading
                : state.failed ? R.string.automatic_notes_error
                : data != null && data.enabled && !data.googleConnected ? R.string.automatic_notes_reconnect
                : R.string.automatic_notes_description);

        binding.automaticNotesRuns.removeAllViews();
        if (data == null || data.runs == null) {
            return;
        }
        for (var run : data.runs) {
            if (run == null || run.status == null) {
                continue;
            }
            addRow(binding.automaticNotesRuns, run.title, getString(AgentUi.automaticNotesStatus(run.status)), "",
                    run.noteId == null ? null : () -> {
                        dashboard.reloadSnapshot();
                        activity.openDetail(NotesViewerFragment.create(run.noteId));
                    });
        }
    }

    private void render(FragmentNotesLibraryBinding binding, MainActivity activity, DashboardViewModel model,
                        @Nullable DashboardSnapshot snapshot) {
        binding.noteRows.removeAllViews();
        var generation = model.generation().getValue();
        boolean running = generation != null && generation.running;
        boolean failed = requestedGeneration && generation != null && !running && generation.noteId == null;
        binding.folderStatus.setVisibility(running || failed ? View.VISIBLE : View.GONE);
        binding.folderStatus.setText(failed ? R.string.library_generation_failed : R.string.generating_notes_live);

        var folders = model.enrolledCourseFolders();
        var cache = model.cacheState().getValue();
        boolean loading = cache == DashboardViewModel.CacheState.LOADING
                || cache == DashboardViewModel.CacheState.REFRESHING;
        binding.folderSync.setEnabled(!loading);
        binding.createNote.setEnabled(snapshot != null);

        if (courseId == null) {
            binding.libraryHeading.setText(R.string.library_heading);
            binding.librarySummary.setText(R.string.library_courses_hint);
            folders.forEach((id, name) -> {
                if (AgentFilters.containsQuery(query, name)) {
                    addRow(binding, name, getString(R.string.library_course_folder), "",
                            () -> activity.openDetail(folder(id, null)));
                }
            });
            showEmpty(binding, folders.isEmpty()
                    ? emptyFolderMessage(cache, R.string.library_no_courses) : R.string.library_no_course_matches);
            return;
        }

        String name = folders.get(courseId);
        if (name == null) {
            binding.libraryHeading.setText(R.string.library_heading);
            binding.librarySummary.setText(R.string.library_courses_hint);
            showEmpty(binding, emptyFolderMessage(cache, R.string.library_course_unavailable));
            return;
        }

        List<Note> notes = snapshot == null ? java.util.Collections.emptyList() : snapshot.notes;
        List<LectureMaterial> materials = model.materials();
        var lectures = new LinkedHashMap<String, Lecture>();
        for (LectureMaterial material : materials) {
            if (courseId.equals(material.courseId)) {
                lectures.computeIfAbsent(material.lectureKey, key -> new Lecture(material.topic)).materials.add(material);
            }
        }
        for (Note note : notes) {
            if (!courseId.equals(note.courseId)) {
                continue;
            }
            Lecture parent = lectures.values().stream().filter(lecture -> lecture.materials.stream()
                    .anyMatch(material -> matchesSource(note, material))).findFirst().orElse(null);
            if (parent == null) {
                parent = lectures.computeIfAbsent("note:" + note.id, key -> new Lecture(note.title));
            }
            parent.notes.add(note);
        }

        if (lectureKey == null) {
            binding.libraryHeading.setText(name);
            binding.librarySummary.setText(R.string.library_lectures_hint);
            lectures.forEach((key, lecture) -> {
                if (AgentFilters.containsQuery(query, lecture.title)
                        || lecture.materials.stream().anyMatch(material -> AgentFilters.containsQuery(query, material.file))) {
                    addRow(binding, lecture.title, getString(R.string.library_lecture_folder), "",
                            () -> activity.openDetail(folder(courseId, key)));
                }
            });
            showEmpty(binding, R.string.library_no_lectures);
            return;
        }

        var lecture = lectures.get(lectureKey);
        binding.libraryHeading.setText(lecture == null ? name : lecture.title);
        binding.librarySummary.setText(R.string.library_lecture_notes_hint);
        if (lecture != null) {
            for (Note note : lecture.notes) {
                if (!AgentFilters.containsQuery(query, note.title, note.sourceFile)) {
                    continue;
                }
                addRow(binding, note.title, note.sourceFile, getString(R.string.view_notes),
                        () -> activity.openDetail(NotesViewerFragment.create(note.id)));
            }
            for (LectureMaterial material : lecture.materials) {
                if (lecture.notes.stream().anyMatch(note -> matchesSource(note, material))
                        || !AgentFilters.containsQuery(query, material.file, material.topic)) {
                    continue;
                }
                boolean supported = material.isSupported();
                RowLibraryNoteBinding row = addRow(binding, material.file, material.type,
                        supported ? "" : getString(R.string.unsupported_lecture), null);
                row.generateNotes.setVisibility(View.VISIBLE);
                row.generateNotes.setEnabled(supported && !running);
                row.generateNotes.setAlpha(supported && !running ? 1f : .55f);
                row.generateNotes.setOnClickListener(button -> {
                    if (supported && !isRunning(model.generation().getValue())) {
                        requestedGeneration = true;
                        model.generate(material);
                    }
                });
            }
        }
        showEmpty(binding, R.string.library_no_lecture_notes);
    }

    private static int emptyFolderMessage(@Nullable DashboardViewModel.CacheState state, int fallback) {
        if (state == DashboardViewModel.CacheState.LOADING || state == DashboardViewModel.CacheState.REFRESHING) {
            return R.string.library_loading_courses;
        }
        if (state == DashboardViewModel.CacheState.ERROR) {
            return R.string.library_course_load_failed;
        }
        return fallback;
    }

    private static boolean matchesSource(Note note, LectureMaterial material) {
        return note.materialId == null ? Objects.equals(note.sourceFile, material.file)
                : note.materialId.equals(material.id);
    }

    private RowLibraryNoteBinding addRow(FragmentNotesLibraryBinding binding, String title, String info,
            String action, @Nullable Runnable click) {
        return addRow(binding.noteRows, title, info, action, click);
    }

    private RowLibraryNoteBinding addRow(LinearLayout container, String title, String info,
            String action, @Nullable Runnable click) {
        var row = RowLibraryNoteBinding.inflate(getLayoutInflater(), container, false);
        row.noteTitle.setText(title);
        row.noteMetadata.setText(info);
        row.noteSource.setText(action);
        row.noteSource.setVisibility(action.isEmpty() ? View.GONE : View.VISIBLE);
        row.driveStatus.setVisibility(View.GONE);
        if (click != null) {
            row.getRoot().setOnClickListener(view -> click.run());
        }
        row.getRoot().setClickable(click != null);
        row.getRoot().setFocusable(click != null);
        container.addView(row.getRoot());
        return row;
    }

    private boolean isRunning(@Nullable DashboardViewModel.Generation generation) {
        return generation != null && generation.running;
    }

    private void showEmpty(FragmentNotesLibraryBinding binding, int message) {
        binding.libraryEmpty.setText(message);
        binding.libraryEmpty.setVisibility(binding.noteRows.getChildCount() == 0 ? View.VISIBLE : View.GONE);
    }

    private static final class Lecture {
        final String title;
        final List<LectureMaterial> materials = new ArrayList<>();
        final List<Note> notes = new ArrayList<>();

        Lecture(String title) {
            this.title = title;
        }
    }
}
