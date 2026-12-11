package com.agentu.app.ui.notes;

import android.content.res.ColorStateList;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.agentu.app.MainActivity;
import com.agentu.app.R;
import com.agentu.app.data.model.DashboardSnapshot;
import com.agentu.app.data.model.DashboardSnapshot.Note;
import com.agentu.app.data.model.NoteContent;
import com.agentu.app.databinding.FragmentNotesLibraryBinding;
import com.agentu.app.databinding.RowLibraryNoteBinding;
import com.agentu.app.utils.AgentFilters;
import com.agentu.app.viewmodel.DashboardViewModel;
import com.google.android.material.chip.Chip;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public final class NotesFragment extends Fragment {
    private static final Pattern COURSE_CODE = Pattern.compile("^([A-Z]{2,10}[ -]?\\d{2,5}[A-Z]?)\\b");

    public NotesFragment() {
        super(R.layout.fragment_notes_library);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedState) {
        FragmentNotesLibraryBinding binding = FragmentNotesLibraryBinding.bind(view);
        MainActivity activity = (MainActivity) requireActivity();
        DashboardViewModel model = new ViewModelProvider(activity).get(DashboardViewModel.class);
        DashboardViewModel.Filters filters = model.noteFilters;
        ViewCompat.setAccessibilityHeading(binding.libraryHeading, true);
        ViewCompat.setAccessibilityHeading(binding.recentHeading, true);
        ViewCompat.setAccessibilityHeading(binding.allNotesHeading, true);
        bindHeader(binding, activity, model.isRemote());
        binding.createNote.setOnClickListener(button -> activity.openDetail(new GenerateNotesFragment()));

        Runnable render = () -> render(binding, activity, model.dashboard().getValue(), filters, model.isRemote());
        binding.search.setText(filters.query);
        binding.search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence text, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence text, int start, int before, int count) {
                filters.query = text.toString();
                render.run();
            }
            @Override public void afterTextChanged(Editable text) {}
        });

        bindCourses(binding, model, null, filters, render);
        model.dashboard().observe(getViewLifecycleOwner(), snapshot -> {
            bindCourses(binding, model, snapshot, filters, render);
            render.run();
        });
    }

    private void bindHeader(FragmentNotesLibraryBinding binding, MainActivity activity, boolean remote) {
        int studentLabel = remote ? R.string.live_student : R.string.demo_student;
        String student = getString(studentLabel);
        binding.profile.setText(remote ? student.substring(0, 1) : getString(R.string.avatar_initials));
        activity.bindNotificationBell(binding.notifications, getViewLifecycleOwner());
        binding.profile.setOnClickListener(avatar -> activity.openProfile());
    }

    private void bindCourses(FragmentNotesLibraryBinding binding, DashboardViewModel model,
            DashboardSnapshot snapshot, DashboardViewModel.Filters filters, Runnable render) {
        Set<String> courses = new LinkedHashSet<>();
        courses.add("");
        courses.addAll(model.courses());
        if (snapshot != null) {
            snapshot.notes.forEach(note -> courses.add(note.course));
            if (!courses.contains(filters.course)) {
                filters.course = "";
            }
        }
        binding.courseChips.setOnCheckedStateChangeListener(null);
        binding.courseChips.removeAllViews();
        for (String course : courses) {
            Chip chip = (Chip) getLayoutInflater().inflate(R.layout.view_assignment_chip, binding.courseChips, false);
            chip.setId(View.generateViewId());
            chip.setTag(course);
            chip.setText(course.isEmpty() ? getString(R.string.library_all_courses) : courseLabel(course));
            if (!course.isEmpty()) {
                chip.setContentDescription(course);
            }
            binding.courseChips.addView(chip);
            if (filters.course.equals(course)) {
                binding.courseChips.check(chip.getId());
            }
        }
        binding.courseChips.setOnCheckedStateChangeListener((group, ids) -> {
            if (!ids.isEmpty()) {
                filters.course = (String) group.findViewById(ids.get(0)).getTag();
                render.run();
            }
        });
    }

    private void render(FragmentNotesLibraryBinding binding, MainActivity activity, DashboardSnapshot data,
            DashboardViewModel.Filters filters, boolean remote) {
        if (data == null) {
            return;
        }
        binding.librarySummary.setText(summary(data.notes, remote));
        List<Note> matches = data.notes.stream()
                .filter(note -> AgentFilters.matchesCourse(filters.course, note.course))
                .filter(note -> matchesQuery(note, filters.query))
                .sorted(Comparator.comparing((Note note) -> note.createdAt).reversed())
                .collect(Collectors.toList());

        binding.latestNote.removeAllViews();
        binding.noteRows.removeAllViews();
        binding.libraryEmpty.setVisibility(matches.isEmpty() ? View.VISIBLE : View.GONE);
        binding.recentHeading.setVisibility(matches.isEmpty() ? View.GONE : View.VISIBLE);
        binding.allNotesHeading.setVisibility(matches.size() > 1 ? View.VISIBLE : View.GONE);
        if (matches.isEmpty()) {
            return;
        }
        addNote(binding.latestNote, matches.get(0), true, activity);
        for (int i = 1; i < matches.size(); i++) {
            addNote(binding.noteRows, matches.get(i), false, activity);
        }
    }

    private String summary(List<Note> notes, boolean remote) {
        String count = getResources().getQuantityString(R.plurals.library_guide_count, notes.size(), notes.size());
        if (!remote) {
            return getString(R.string.preview_detail, count, getString(R.string.library_demo_status));
        }
        long saved = notes.stream().filter(note -> note.driveState == Note.DriveState.SAVED).count();
        String status = saved == 0 ? getString(R.string.library_no_drive_sync)
                : saved == notes.size() ? getString(R.string.library_synced) : getString(R.string.library_saved_count, saved);
        return getString(R.string.preview_detail, count, status);
    }

    private boolean matchesQuery(Note note, String query) {
        if (AgentFilters.containsQuery(query, value(note.title), value(note.course), value(note.sourceFile))) {
            return true;
        }
        NoteContent content = note.content;
        return content != null && AgentFilters.containsQuery(query, value(content.overview), value(content.concepts),
                value(content.definitions), value(content.example), value(content.summary));
    }

    private void addNote(LinearLayout parent, Note note, boolean featured, MainActivity activity) {
        RowLibraryNoteBinding row = RowLibraryNoteBinding.inflate(getLayoutInflater(), parent, false);
        if (featured) {
            row.getRoot().setCardBackgroundColor(color(R.color.home_sage));
            row.documentThumbnail.setImageResource(R.drawable.ic_library_document_featured);
            row.noteTitle.setTextAppearance(R.style.AgentU_Home_Section);
        }
        String date = note.createdAt.atZone(ZoneId.systemDefault())
                .format(DateTimeFormatter.ofPattern("MMM d", Locale.getDefault()));
        row.noteMetadata.setText(getString(R.string.preview_detail, courseLabel(note.course), date));
        row.noteTitle.setText(note.title);
        row.noteSource.setText(value(note.sourceFile).isEmpty() ? getString(R.string.library_source_unavailable)
                : getString(R.string.library_source, note.sourceFile));
        bindDriveStatus(row, note.driveState, featured);
        row.getRoot().setOnClickListener(button -> activity.openDetail(NotesViewerFragment.create(note.id)));
        parent.addView(row.getRoot());
    }

    private void bindDriveStatus(RowLibraryNoteBinding row, Note.DriveState driveState, boolean featured) {
        boolean saved = driveState == Note.DriveState.SAVED;
        boolean failed = driveState == Note.DriveState.FAILED;
        int label = saved ? (featured ? R.string.library_drive : R.string.library_saved)
                : failed ? R.string.library_sync_failed
                : driveState == Note.DriveState.DEMO_SAVED ? R.string.drive_saved : R.string.library_local;
        int tint = color(failed ? R.color.home_amber_ink : saved ? R.color.home_forest : R.color.home_muted);
        row.driveStatus.setText(label);
        row.driveStatus.setTextColor(tint);
        if (saved) {
            row.driveStatus.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_assignment_cache, 0, 0, 0);
            row.driveStatus.setCompoundDrawableTintList(ColorStateList.valueOf(tint));
            if (featured) {
                row.driveStatus.setBackgroundResource(R.drawable.bg_home_tile);
                row.driveStatus.setBackgroundTintList(ColorStateList.valueOf(color(R.color.home_pale)));
            }
        }
    }

    private String courseLabel(String course) {
        Matcher code = COURSE_CODE.matcher(value(course));
        return code.find() ? code.group(1) : course;
    }

    private String value(String text) {
        return text == null ? "" : text;
    }

    private int color(int id) {
        return ContextCompat.getColor(requireContext(), id);
    }
}
