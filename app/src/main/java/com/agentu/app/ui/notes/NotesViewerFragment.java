package com.agentu.app.ui.notes;

import android.content.res.ColorStateList;
import android.graphics.Rect;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.agentu.app.R;
import com.agentu.app.data.model.DashboardSnapshot;
import com.agentu.app.data.model.DashboardSnapshot.Note;
import com.agentu.app.data.model.DashboardSnapshot.Note.DriveState;
import com.agentu.app.data.model.NoteContent;
import com.agentu.app.databinding.FragmentNotesViewerBinding;
import com.agentu.app.databinding.RowViewerDefinitionBinding;
import com.agentu.app.ui.main.AgentDetails;
import com.agentu.app.utils.AgentUi;
import com.agentu.app.viewmodel.DashboardViewModel;
import com.agentu.app.viewmodel.DashboardViewModel.CacheState;
import com.google.android.material.chip.Chip;
import io.noties.markwon.Markwon;
import io.noties.markwon.ext.tables.TablePlugin;
import io.noties.markwon.ext.tables.TableTheme;

import java.text.BreakIterator;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class NotesViewerFragment extends Fragment {
    private static final String SECTION = "viewer_section";
    private static final String RETRY_REQUESTED = "viewer_retry_requested";
    private static final Pattern COURSE_CODE = Pattern.compile("^([A-Z]{2,10}[ -]?\\d{2,5}[A-Z]?)\\b");
    private static final Pattern LIST_MARKER = Pattern.compile("^(?:[•*–-]\\s+|\\d+[.)]\\s+)");
    private static final Pattern TABLE_SEPARATOR =
            Pattern.compile("^\\|?\\s*:?-{3,}:?\\s*(?:\\|\\s*:?-{3,}:?\\s*)+\\|?$");

    private int selectedSection;
    private boolean retryRequested;

    public NotesViewerFragment() {
        super(R.layout.fragment_notes_viewer);
    }

    public static NotesViewerFragment create(String id) {
        return AgentDetails.arguments(new NotesViewerFragment(), id);
    }

    @Override
    public void onCreate(@Nullable Bundle savedState) {
        super.onCreate(savedState);
        if (savedState != null) {
            selectedSection = savedState.getInt(SECTION);
            retryRequested = savedState.getBoolean(RETRY_REQUESTED);
        }
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle state) {
        state.putInt(SECTION, selectedSection);
        state.putBoolean(RETRY_REQUESTED, retryRequested);
        super.onSaveInstanceState(state);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedState) {
        FragmentNotesViewerBinding binding = FragmentNotesViewerBinding.bind(view);
        DashboardViewModel model = new ViewModelProvider(requireActivity()).get(DashboardViewModel.class);
        Markwon markdown = markdownRenderer();
        binding.viewerBack.setOnClickListener(button -> requireActivity().getOnBackPressedDispatcher().onBackPressed());
        bindSections(binding);
        String noteId = AgentDetails.id(this);
        model.dashboard().observe(getViewLifecycleOwner(), snapshot -> {
            Note note = findNote(snapshot, noteId);
            binding.viewerMissing.setVisibility(note == null ? View.VISIBLE : View.GONE);
            binding.viewerContent.setVisibility(note == null ? View.GONE : View.VISIBLE);
            if (note != null) {
                renderContent(binding, note, markdown);
            }
            renderDrive(binding, model, note);
        });
        model.cacheState().observe(getViewLifecycleOwner(), state -> {
            if (state != CacheState.REFRESHING) {
                retryRequested = false;
            }
            renderDrive(binding, model, findNote(model.dashboard().getValue(), noteId));
        });
        binding.viewerOpenDrive.setOnClickListener(button -> {
            Note note = findNote(model.dashboard().getValue(), noteId);
            if (note != null) {
                AgentUi.openHttps(requireContext(), note.driveUrl, R.string.drive_unavailable);
            }
        });
        binding.viewerRetry.setOnClickListener(button -> {
            Note note = findNote(model.dashboard().getValue(), noteId);
            if (note != null && (note.driveState == DriveState.FAILED || (model.isRemote() && note.driveState == DriveState.LOCAL)) && !busy(model)) {
                retryRequested = true;
                model.retryDriveSave(note.id);
            }
        });
    }

    @Nullable
    private Note findNote(@Nullable DashboardSnapshot snapshot, String id) {
        return snapshot == null ? null : snapshot.notes.stream()
                .filter(note -> note.id.equals(id)).findFirst().orElse(null);
    }

    private void bindSections(FragmentNotesViewerBinding binding) {
        ViewCompat.setAccessibilityHeading(binding.viewerTitle, true);
        ViewCompat.setAccessibilityHeading(binding.summaryHeading, true);
        TextView[] sections = {binding.overviewHeading, binding.conceptsHeading,
                binding.definitionsHeading, binding.practicalHeading};
        int[] labels = {R.string.overview, R.string.viewer_concepts_chip,
                R.string.viewer_definitions_chip, R.string.viewer_practical_chip};
        for (int i = 0; i < sections.length; i++) {
            int index = i;
            TextView heading = sections[i];
            ViewCompat.setAccessibilityHeading(heading, true);
            Chip chip = (Chip) getLayoutInflater().inflate(R.layout.view_assignment_chip, binding.viewerSections, false);
            chip.setId(View.generateViewId());
            chip.setText(labels[i]);
            chip.setOnClickListener(button -> {
                selectedSection = index;
                binding.viewerSections.check(chip.getId());
                Rect location = new Rect();
                heading.getDrawingRect(location);
                binding.viewerScroll.offsetDescendantRectToMyCoords(heading, location);
                binding.viewerScroll.smoothScrollTo(0, Math.max(0, location.top));
            });
            binding.viewerSections.addView(chip);
            if (i == selectedSection) {
                binding.viewerSections.check(chip.getId());
            }
        }
    }

    private void renderContent(FragmentNotesViewerBinding binding, Note note, Markwon markdown) {
        String course = value(note.course);
        Matcher code = COURSE_CODE.matcher(course);
        binding.viewerCourse.setText(code.find() ? code.group(1) : course);
        binding.viewerCourse.setContentDescription(course);
        String date = note.createdAt.atZone(ZoneId.systemDefault())
                .format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM));
        String readTime = readingTime(note.content);
        binding.viewerMetadata.setText(readTime.isEmpty() ? date : getString(R.string.preview_detail, readTime, date));
        binding.viewerTitle.setText(note.title);
        binding.viewerSource.setText(value(note.sourceFile).isEmpty() ? getString(R.string.library_source_unavailable)
                : getString(R.string.library_source, note.sourceFile));

        NoteContent content = note.content;
        markdown.setMarkdown(binding.overviewBody, sectionText(content == null ? null : content.overview));
        markdown.setMarkdown(binding.conceptsBody, sectionText(content == null ? null : content.concepts));
        renderDefinitions(binding, content == null ? "" : content.definitions, markdown);
        markdown.setMarkdown(binding.practicalBody, sectionText(content == null ? null : content.example));
        markdown.setMarkdown(binding.summaryBody, sectionText(content == null ? null : content.summary));
    }

    private Markwon markdownRenderer() {
        int border = ContextCompat.getColor(requireContext(), R.color.home_border);
        int header = ContextCompat.getColor(requireContext(), R.color.home_sage);
        int odd = ContextCompat.getColor(requireContext(), R.color.white);
        int even = ContextCompat.getColor(requireContext(), R.color.home_pale);
        TableTheme tableTheme = TableTheme.emptyBuilder()
                .tableBorderColor(border)
                .tableBorderWidth(getResources().getDimensionPixelSize(R.dimen.viewer_table_border_width))
                .tableCellPadding(getResources().getDimensionPixelSize(R.dimen.viewer_table_cell_padding))
                .tableHeaderRowBackgroundColor(header)
                .tableOddRowBackgroundColor(odd)
                .tableEvenRowBackgroundColor(even)
                .build();
        return Markwon.builder(requireContext())
                .usePlugin(TablePlugin.create(tableTheme))
                .build();
    }

    private void renderDrive(FragmentNotesViewerBinding binding, DashboardViewModel model, @Nullable Note note) {
        boolean hasLink = note != null && isHttps(note.driveUrl);
        boolean canRetry = note != null && (note.driveState == DriveState.FAILED || (model.isRemote() && note.driveState == DriveState.LOCAL)) && !busy(model);
        binding.viewerOpenDrive.setEnabled(hasLink);
        binding.viewerOpenDrive.setAlpha(hasLink ? 1f : .55f);
        binding.viewerRetry.setEnabled(canRetry);
        binding.viewerRetry.setAlpha(canRetry ? 1f : .55f);
        binding.viewerDriveStatus.setVisibility(note == null ? View.GONE : View.VISIBLE);
        if (note == null) {
            return;
        }

        boolean saving = retryRequested && model.cacheState().getValue() == CacheState.REFRESHING;
        boolean synced = note.driveState == DriveState.SAVED && !saving;
        boolean failed = note.driveState == DriveState.FAILED && !saving;
        int label = saving ? R.string.viewer_saving : synced ? R.string.viewer_synced
                : note.driveState == DriveState.LOCAL && model.isRemote() ? R.string.viewer_local
                : AgentUi.driveLabel(note.driveState, model.isRemote());
        int tint = color(failed ? R.color.home_amber_ink : R.color.home_forest);
        binding.viewerDriveStatus.setText(label);
        binding.viewerDriveStatus.setTextColor(tint);
        binding.viewerDriveStatus.setBackgroundTintList(ColorStateList.valueOf(
                color(failed ? R.color.home_amber : R.color.home_sage)));
        binding.viewerDriveStatus.setCompoundDrawablesRelativeWithIntrinsicBounds(
                synced ? R.drawable.ic_assignment_cache : 0, 0, 0, 0);
        binding.viewerDriveStatus.setCompoundDrawableTintList(ColorStateList.valueOf(tint));
    }

    private boolean busy(DashboardViewModel model) {
        CacheState state = model.cacheState().getValue();
        return state == CacheState.LOADING || state == CacheState.REFRESHING;
    }

    private boolean isHttps(@Nullable String link) {
        if (link == null) {
            return false;
        }
        Uri uri = Uri.parse(link);
        return "https".equalsIgnoreCase(uri.getScheme()) && uri.getHost() != null;
    }

    private String readingTime(@Nullable NoteContent content) {
        String text = content == null ? "" : String.join(" ", value(content.overview), value(content.concepts),
                value(content.definitions), value(content.example), value(content.summary)).trim();
        if (text.isEmpty()) {
            return "";
        }
        int words = text.split("\\s+").length;
        int minutes = Math.max(1, (int) Math.ceil(words / 200.0));
        return getResources().getQuantityString(R.plurals.viewer_read_time, minutes, minutes);
    }

    private void renderDefinitions(FragmentNotesViewerBinding binding, @Nullable String text, Markwon markdown) {
        binding.definitionCards.removeAllViews();
        boolean hasTable = containsMarkdownTable(text);
        binding.definitionMarkdown.setVisibility(hasTable ? View.VISIBLE : View.GONE);
        binding.definitionCards.setVisibility(hasTable ? View.GONE : View.VISIBLE);
        if (hasTable) {
            markdown.setMarkdown(binding.definitionMarkdown, value(text));
            return;
        }
        List<String> cards = new ArrayList<>();
        for (String entry : entries(text)) {
            if (termSeparator(entry) >= 0 || cards.isEmpty()) {
                cards.add(entry);
            } else {
                int last = cards.size() - 1;
                cards.set(last, cards.get(last) + " " + entry);
            }
        }
        if (cards.isEmpty()) {
            cards.add(sectionText(text));
        }
        for (String item : cards) {
            RowViewerDefinitionBinding row = RowViewerDefinitionBinding.inflate(
                    getLayoutInflater(), binding.definitionCards, false);
            int separator = termSeparator(item);
            row.definitionTerm.setVisibility(separator >= 0 ? View.VISIBLE : View.GONE);
            if (separator >= 0) {
                markdown.setMarkdown(row.definitionTerm, item.substring(0, separator));
            }
            markdown.setMarkdown(row.definitionMeaning,
                    separator >= 0 ? item.substring(separator + 1).trim() : item);
            binding.definitionCards.addView(row.getRoot());
        }
    }

    private boolean containsMarkdownTable(@Nullable String text) {
        String[] lines = value(text).split("\\R");
        for (int i = 0; i + 1 < lines.length; i++) {
            if (lines[i].contains("|") && TABLE_SEPARATOR.matcher(lines[i + 1].trim()).matches()) {
                return true;
            }
        }
        return false;
    }

    private List<String> entries(@Nullable String text) {
        List<String> result = new ArrayList<>();
        for (String line : value(text).split("\\R+")) {
            String trimmed = line.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            Matcher marker = LIST_MARKER.matcher(trimmed);
            if (marker.find()) {
                result.add(trimmed.substring(marker.end()).trim());
                continue;
            }
            java.text.BreakIterator sentences = java.text.BreakIterator.getSentenceInstance();
            sentences.setText(trimmed);
            for (int start = sentences.first(), end = sentences.next(); end != BreakIterator.DONE;
                    start = end, end = sentences.next()) {
                result.add(trimmed.substring(start, end).trim());
            }
        }
        return result;
    }

    private int termSeparator(String text) {
        int index = text.indexOf(": ");
        return index > 0 && index <= 60 ? index : -1;
    }

    private String sectionText(@Nullable String text) {
        return value(text).trim().isEmpty() ? getString(R.string.viewer_section_empty) : text;
    }

    private String value(@Nullable String text) {
        return text == null ? "" : text;
    }

    private int color(int id) {
        return ContextCompat.getColor(requireContext(), id);
    }
}
