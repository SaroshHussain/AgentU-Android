package com.agentu.app.ui.assignments;

import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.View;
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
import com.agentu.app.data.model.DeadlineStatus;
import com.agentu.app.databinding.FragmentAssignmentsBinding;
import com.agentu.app.databinding.RowAssignmentGroupedBinding;
import com.agentu.app.utils.AgentFilters;
import com.agentu.app.utils.AgentUi;
import com.agentu.app.viewmodel.DashboardViewModel;
import com.agentu.app.viewmodel.DashboardViewModel.CacheState;
import com.google.android.material.chip.Chip;

import java.text.NumberFormat;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.time.temporal.WeekFields;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public final class AssignmentsFragment extends Fragment {
    private static final DeadlineStatus[] FILTERS = {
            DeadlineStatus.ALL, DeadlineStatus.PENDING, DeadlineStatus.OVERDUE, DeadlineStatus.SUBMITTED
    };
    private static final Pattern COURSE_CODE = Pattern.compile("^([A-Z]{2,10}[ -]?\\d{2,5}[A-Z]?)\\b");

    public AssignmentsFragment() {
        super(R.layout.fragment_assignments);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedState) {
        FragmentAssignmentsBinding binding = FragmentAssignmentsBinding.bind(view);
        MainActivity activity = (MainActivity) requireActivity();
        DashboardViewModel model = new ViewModelProvider(activity).get(DashboardViewModel.class);
        DashboardViewModel.Filters filters = model.assignmentFilters;
        ViewCompat.setAccessibilityHeading(binding.assignmentsHeading, true);
        setupHeader(binding, activity, model.isRemote());
        binding.assignmentSync.setOnClickListener(button -> model.retryCache());

        Runnable render = () -> render(binding, activity, model.dashboard().getValue(), filters);
        bindChips(binding, filters, render);
        bindCourses(binding, model, null, filters, render);
        model.dashboard().observe(getViewLifecycleOwner(), snapshot -> {
            bindCourses(binding, model, snapshot, filters, render);
            render.run();
            renderSync(binding, activity, model);
        });
        model.cacheState().observe(getViewLifecycleOwner(), state -> renderSync(binding, activity, model));
        activity.connectivity().observe(getViewLifecycleOwner(), connected -> renderSync(binding, activity, model));
        render.run();
    }

    private void setupHeader(FragmentAssignmentsBinding binding, MainActivity activity, boolean remote) {
        int studentLabel = remote ? R.string.live_student : R.string.demo_student;
        String student = getString(studentLabel);
        binding.profile.setText(remote ? student.substring(0, 1) : getString(R.string.avatar_initials));
        activity.bindNotificationBell(binding.notifications, getViewLifecycleOwner());
        binding.profile.setOnClickListener(avatar -> activity.openProfile());
    }

    private void bindChips(FragmentAssignmentsBinding binding, DashboardViewModel.Filters filters, Runnable render) {
        int selected = View.NO_ID;
        if (filters.status == DeadlineStatus.DUE_SOON) {
            filters.status = DeadlineStatus.PENDING;
        }
        for (DeadlineStatus filter : FILTERS) {
            Chip chip = (Chip) getLayoutInflater().inflate(R.layout.view_assignment_chip, binding.statusChips, false);
            chip.setId(View.generateViewId());
            chip.setTag(filter);
            chip.setText(filter == DeadlineStatus.ALL ? R.string.assignment_filter_all : AgentUi.statusLabel(filter));
            binding.statusChips.addView(chip);
            if (filter == filters.status) {
                selected = chip.getId();
            }
        }
        binding.statusChips.check(selected);
        binding.statusChips.setOnCheckedStateChangeListener((group, ids) -> {
            if (!ids.isEmpty()) {
                filters.status = (DeadlineStatus) group.findViewById(ids.get(0)).getTag();
                render.run();
            }
        });
    }

    private void bindCourses(FragmentAssignmentsBinding binding, DashboardViewModel model, DashboardSnapshot snapshot,
            DashboardViewModel.Filters filters, Runnable render) {
        Set<String> courses = new LinkedHashSet<>(model.courses());
        if (snapshot != null) {
            snapshot.assignments.forEach(item -> courses.add(item.course));
            if (!courses.contains(filters.course)) {
                filters.course = "";
            }
        }
        List<String> options = new ArrayList<>();
        options.add(getString(R.string.all_courses));
        options.addAll(courses);
        AgentUi.dropdown(binding.course, options);
        binding.course.setText(filters.course.isEmpty() ? options.get(0) : filters.course, false);
        binding.course.setOnItemClickListener((parent, view, position, rowId) -> {
            filters.course = position == 0 ? "" : options.get(position);
            render.run();
        });
    }

    private void render(FragmentAssignmentsBinding binding, MainActivity activity, DashboardSnapshot snapshot,
            DashboardViewModel.Filters filters) {
        List<Assignment> assignments = snapshot == null ? new ArrayList<>() : snapshot.assignments.stream()
                .filter(item -> AgentFilters.matchesCourse(filters.course, item.course))
                .sorted(Comparator.comparing(item -> item.dueAt, Comparator.nullsLast(Comparator.naturalOrder())))
                .collect(Collectors.toList());
        ZonedDateTime now = ZonedDateTime.now();
        renderWeekly(binding, assignments, now);

        List<Assignment> overdue = new ArrayList<>();
        List<Assignment> today = new ArrayList<>();
        List<Assignment> upcoming = new ArrayList<>();
        List<Assignment> submitted = new ArrayList<>();
        for (Assignment assignment : assignments) {
            DeadlineStatus status = DeadlineStatus.forAssignment(assignment, now.toInstant());
            if (!matchesStatus(filters.status, status)) {
                continue;
            }
            LocalDate due = assignment.dueAt == null ? null : assignment.dueAt.atZone(now.getZone()).toLocalDate();
            if (status == DeadlineStatus.OVERDUE) {
                overdue.add(assignment);
            } else if (now.toLocalDate().equals(due)) {
                today.add(assignment);
            } else if (assignment.submitted && due != null && due.isBefore(now.toLocalDate())) {
                submitted.add(assignment);
            } else {
                upcoming.add(assignment);
            }
        }
        binding.assignmentGroups.removeAllViews();
        addGroup(binding, activity, overdue, R.string.overdue, R.color.assignment_overdue_border, now);
        addGroup(binding, activity, today, R.string.assignment_today, R.color.assignment_today_border, now);
        addGroup(binding, activity, upcoming, R.string.assignment_upcoming, R.color.home_border, now);
        addGroup(binding, activity, submitted, R.string.submitted, R.color.home_border, now);
        binding.assignmentEmpty.setVisibility(snapshot != null && binding.assignmentGroups.getChildCount() == 0
                ? View.VISIBLE : View.GONE);
    }

    private boolean matchesStatus(DeadlineStatus selected, DeadlineStatus status) {
        return selected == DeadlineStatus.ALL || selected == status
                || (selected == DeadlineStatus.PENDING && status == DeadlineStatus.DUE_SOON);
    }

    private void renderWeekly(FragmentAssignmentsBinding binding, List<Assignment> assignments, ZonedDateTime now) {
        WeekFields week = WeekFields.of(Locale.getDefault());
        LocalDate start = now.toLocalDate().with(week.dayOfWeek(), 1);
        LocalDate end = start.plusWeeks(1);
        EnumMap<DeadlineStatus, Integer> counts = new EnumMap<>(DeadlineStatus.class);
        int total = 0;
        for (Assignment item : assignments) {
            if (item.dueAt == null) {
                continue;
            }
            LocalDate due = item.dueAt.atZone(now.getZone()).toLocalDate();
            if (!due.isBefore(start) && due.isBefore(end)) {
                total++;
                DeadlineStatus status = DeadlineStatus.forAssignment(item, now.toInstant());
                counts.merge(status, 1, Integer::sum);
            }
        }
        int submitted = counts.getOrDefault(DeadlineStatus.SUBMITTED, 0);
        int percent = total == 0 ? 0 : Math.round(submitted * 100f / total);
        binding.weekTitle.setText(getString(R.string.assignment_week_completion, start.get(week.weekOfWeekBasedYear())));
        binding.completion.setText(getString(R.string.assignment_completion_value, percent, submitted, total));
        binding.weeklyProgress.setProgressCompat(percent, false);
        NumberFormat number = NumberFormat.getIntegerInstance();
        binding.pendingCount.setText(number.format(counts.getOrDefault(DeadlineStatus.PENDING, 0)));
        binding.soonCount.setText(number.format(counts.getOrDefault(DeadlineStatus.DUE_SOON, 0)));
        binding.overdueCount.setText(number.format(counts.getOrDefault(DeadlineStatus.OVERDUE, 0)));
        binding.submittedCount.setText(number.format(submitted));
    }

    private void addGroup(FragmentAssignmentsBinding binding, MainActivity activity, List<Assignment> group,
            int title, int border, ZonedDateTime now) {
        if (group.isEmpty()) {
            return;
        }
        TextView label = new TextView(requireContext());
        label.setTextAppearance(R.style.AgentU_Assignments_Group);
        label.setText(getString(R.string.assignment_group_count, getString(title), group.size()));
        int gap = getResources().getDimensionPixelSize(R.dimen.home_gap);
        label.setPadding(0, gap, 0, gap);
        if (title == R.string.overdue) {
            label.setTextColor(color(R.color.home_red_ink));
        }
        ViewCompat.setAccessibilityHeading(label, true);
        binding.assignmentGroups.addView(label);

        for (Assignment assignment : group) {
            RowAssignmentGroupedBinding row = RowAssignmentGroupedBinding.inflate(getLayoutInflater(), binding.assignmentGroups, false);
            DeadlineStatus status = DeadlineStatus.forAssignment(assignment, now.toInstant());
            Matcher code = COURSE_CODE.matcher(assignment.course);
            row.rowCourse.setText(code.find() ? code.group(1) : assignment.course);
            row.rowCourse.setContentDescription(assignment.course);
            row.rowTitle.setText(assignment.title);
            row.rowDue.setText(deadlineText(assignment.dueAt, now, status));
            boolean late = status == DeadlineStatus.OVERDUE;
            boolean soon = status == DeadlineStatus.DUE_SOON;
            boolean done = status == DeadlineStatus.SUBMITTED;
            row.rowStatus.setText(late ? getString(R.string.assignment_missing)
                    : soon ? dueSoonLabel(assignment.dueAt, now)
                    : getString(done ? R.string.submitted : R.string.assignment_assigned));
            row.rowStatus.setBackgroundTintList(ColorStateList.valueOf(color(late ? R.color.home_red
                    : soon ? R.color.home_amber : done ? R.color.home_sage : R.color.home_pale)));
            row.rowStatus.setTextColor(color(late ? R.color.home_red_ink : soon ? R.color.home_amber_ink : R.color.home_forest));
            if (late || (soon && title == R.string.assignment_today)) {
                row.rowDue.setTextColor(color(late ? R.color.home_red_ink : R.color.home_amber_ink));
            }
            row.getRoot().setStrokeColor(color(border));
            row.getRoot().setOnClickListener(view -> activity.openDetail(AssignmentDetailsFragment.create(assignment.id)));
            binding.assignmentGroups.addView(row.getRoot());
        }
    }

    private String deadlineText(Instant dueAt, ZonedDateTime now, DeadlineStatus status) {
        if (dueAt == null) {
            return getString(R.string.assignment_no_due);
        }
        ZonedDateTime due = dueAt.atZone(now.getZone());
        LocalDate today = now.toLocalDate();
        String time = due.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT));
        if (status == DeadlineStatus.OVERDUE) {
            int days = (int) Math.min(Integer.MAX_VALUE, Duration.between(dueAt, now.toInstant()).toDays());
            String deadline = getString(R.string.assignment_due, due.format(DateTimeFormatter.ofPattern("MMM d", Locale.getDefault())));
            return days == 0 ? deadline : getString(R.string.preview_detail, deadline,
                    getResources().getQuantityString(R.plurals.assignment_days_late, days, days));
        }
        if (due.toLocalDate().equals(today)) {
            return getString(R.string.assignment_today_due, time);
        }
        if (due.toLocalDate().equals(today.plusDays(1))) {
            return getString(R.string.assignment_tomorrow_due, time);
        }
        return AgentUi.dateTime(dueAt);
    }

    private String dueSoonLabel(Instant due, ZonedDateTime now) {
        long hours = Duration.between(now.toInstant(), due).toHours();
        if (hours == 0) {
            return getString(R.string.assignment_under_hour);
        }
        if (hours < 24) {
            int value = (int) hours;
            return getResources().getQuantityString(R.plurals.assignment_hours_left, value, value);
        }
        return getString(R.string.due_soon);
    }

    private void renderSync(FragmentAssignmentsBinding binding, MainActivity activity, DashboardViewModel model) {
        CacheState state = model.cacheState().getValue();
        DashboardSnapshot snapshot = model.dashboard().getValue();
        String timestamp = snapshot == null || snapshot.refreshedAt == null ? null : AgentUi.dateTime(snapshot.refreshedAt);
        binding.syncSubtitle.setText(model.isRemote()
                ? getString(R.string.assignment_classroom_subtitle, timestamp == null
                        ? getString(R.string.assignment_sync_not_reported) : getString(R.string.assignment_sync_time, timestamp))
                : getString(R.string.assignment_sample_subtitle));
        boolean disconnected = Boolean.FALSE.equals(activity.connectivity().getValue());
        boolean busy = state == CacheState.LOADING || state == CacheState.REFRESHING;
        String message;
        if (busy) {
            message = getString(state == CacheState.LOADING ? R.string.loading_cache
                    : model.isRemote() ? R.string.refreshing_backend : R.string.refreshing_cache);
        } else if (disconnected) {
            message = snapshot != null && !snapshot.assignments.isEmpty()
                    ? getString(R.string.assignment_offline_cache, timestamp == null
                            ? getString(R.string.assignment_cached) : getString(R.string.assignment_sync_time, timestamp))
                    : getString(R.string.assignment_offline_empty);
        } else if (state == CacheState.ERROR) {
            message = getString(model.isRemote() ? R.string.backend_error_retry : R.string.cache_error_retry);
        } else {
            message = timestamp == null ? getString(R.string.assignment_sync_not_reported)
                    : getString(model.isRemote() ? R.string.assignment_sync_time : R.string.sync_last, timestamp);
        }
        binding.assignmentSync.setText(message);
        binding.assignmentSync.setEnabled(!busy);
    }

    private int color(int id) {
        return ContextCompat.getColor(requireContext(), id);
    }
}
