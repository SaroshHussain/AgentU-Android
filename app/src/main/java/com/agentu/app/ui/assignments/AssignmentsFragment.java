package com.agentu.app.ui.assignments;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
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
import com.agentu.app.data.remote.BackendConfig;
import com.agentu.app.data.remote.RemoteSession;
import com.agentu.app.databinding.FragmentAssignmentsBinding;
import com.agentu.app.databinding.RowAssignmentGroupedBinding;
import com.agentu.app.ui.auth.LoginActivity;
import com.agentu.app.utils.AgentFilters;
import com.agentu.app.utils.AgentUi;
import com.agentu.app.viewmodel.DashboardViewModel;
import com.agentu.app.viewmodel.DashboardViewModel.CacheState;
import com.google.android.material.chip.Chip;

import java.text.NumberFormat;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

public final class AssignmentsFragment extends Fragment {
    private static final DeadlineStatus[] FILTERS = {
            DeadlineStatus.ALL, DeadlineStatus.PENDING, DeadlineStatus.DUE_SOON,
            DeadlineStatus.OVERDUE, DeadlineStatus.SUBMITTED
    };

    public AssignmentsFragment() {
        super(R.layout.fragment_assignments);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedState) {
        FragmentAssignmentsBinding binding = FragmentAssignmentsBinding.bind(view);
        MainActivity activity = (MainActivity) requireActivity();
        DashboardViewModel model = new ViewModelProvider(activity).get(DashboardViewModel.class);
        DashboardViewModel.Filters filters = model.assignmentFilters;
        RemoteSession session = RemoteSession.active();
        boolean missingCoursework = session != null && !BackendConfig.hasClassroomAccess(session.grantedScopes());
        binding.classroomPermission.setVisibility(missingCoursework ? View.VISIBLE : View.GONE);
        binding.connectCoursework.setVisibility(missingCoursework ? View.VISIBLE : View.GONE);
        binding.connectCoursework.setOnClickListener(button -> startActivity(
                new Intent(activity, LoginActivity.class).putExtra(LoginActivity.REVIEW_CONNECTIONS, true)));
        binding.assignmentSync.setOnClickListener(button -> model.retryCache());

        Runnable render = () -> render(binding, activity, model, model.dashboard().getValue(), filters);
        int allStatuses = bindChips(binding, filters, render);
        bindSearch(binding, filters, render);
        bindCourses(binding, model, model.dashboard().getValue(), filters, render);
        binding.assignmentClearFilters.setOnClickListener(button -> {
            filters.course = "";
            filters.query = "";
            filters.status = DeadlineStatus.ALL;
            binding.course.setText(getString(R.string.all_courses), false);
            binding.assignmentSearch.setText("");
            binding.statusChips.check(allStatuses);
            render.run();
        });
        model.dashboard().observe(getViewLifecycleOwner(), snapshot -> {
            bindCourses(binding, model, snapshot, filters, render);
            render.run();
            renderSync(binding, activity, model);
        });
        model.cacheState().observe(getViewLifecycleOwner(), state -> {
            renderSync(binding, activity, model);
            render.run();
        });
        activity.connectivity().observe(getViewLifecycleOwner(), connected -> {
            renderSync(binding, activity, model);
            render.run();
        });
        render.run();
    }

    private void bindSearch(FragmentAssignmentsBinding binding, DashboardViewModel.Filters filters, Runnable render) {
        binding.assignmentSearch.setText(filters.query);
        binding.assignmentSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence text, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence text, int start, int before, int count) {
                filters.query = text.toString();
                render.run();
            }

            @Override
            public void afterTextChanged(Editable text) {}
        });
    }

    private int bindChips(FragmentAssignmentsBinding binding, DashboardViewModel.Filters filters, Runnable render) {
        int selected = View.NO_ID;
        int allStatuses = View.NO_ID;
        for (DeadlineStatus filter : FILTERS) {
            Chip chip = (Chip) getLayoutInflater().inflate(R.layout.view_assignment_chip, binding.statusChips, false);
            chip.setId(View.generateViewId());
            chip.setTag(filter);
            chip.setText(filter == DeadlineStatus.ALL ? R.string.assignment_filter_all : AgentUi.statusLabel(filter));
            binding.statusChips.addView(chip);
            if (filter == DeadlineStatus.ALL) {
                allStatuses = chip.getId();
            }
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
        return allStatuses;
    }

    private void bindCourses(FragmentAssignmentsBinding binding, DashboardViewModel model, DashboardSnapshot snapshot,
            DashboardViewModel.Filters filters, Runnable render) {
        Set<String> courses = new LinkedHashSet<>(model.activeCourses());
        if (snapshot != null && !courses.contains(filters.course)) {
            filters.course = "";
        }
        List<String> options = new ArrayList<>();
        options.add(getString(R.string.all_courses));
        options.addAll(courses);
        binding.course.setEnabled(!courses.isEmpty());
        AgentUi.dropdown(binding.course, options);
        binding.course.setText(filters.course.isEmpty() ? options.get(0) : filters.course, false);
        binding.course.setOnItemClickListener((parent, view, position, rowId) -> {
            filters.course = position == 0 ? "" : options.get(position);
            binding.course.setText(options.get(position), false);
            render.run();
        });
    }

    private void render(FragmentAssignmentsBinding binding, MainActivity activity, DashboardViewModel model,
            DashboardSnapshot snapshot,
            DashboardViewModel.Filters filters) {
        Set<String> enrolledCourses = new LinkedHashSet<>(model.activeCourses());
        List<Assignment> assignments = snapshot == null ? java.util.Collections.emptyList() : snapshot.assignments.stream()
                .filter(item -> enrolledCourses.contains(item.course))
                .filter(item -> AgentFilters.matchesCourse(filters.course, item.course))
                .sorted(Comparator.comparing(item -> item.dueAt, Comparator.nullsLast(Comparator.naturalOrder())))
                .collect(Collectors.toList());
        ZonedDateTime now = ZonedDateTime.now();
        boolean unknownCounts = binding.classroomPermission.getVisibility() == View.VISIBLE
                && (snapshot == null || snapshot.assignments.isEmpty());
        binding.assignmentOverview.setVisibility(snapshot != null && !unknownCounts ? View.VISIBLE : View.GONE);
        renderCounts(binding, assignments, now);

        List<Assignment> overdue = new ArrayList<>();
        List<Assignment> today = new ArrayList<>();
        List<Assignment> upcoming = new ArrayList<>();
        List<Assignment> submitted = new ArrayList<>();
        List<Assignment> undated = new ArrayList<>();
        for (Assignment assignment : assignments) {
            DeadlineStatus status = DeadlineStatus.forAssignment(assignment, now.toInstant());
            if (!matchesStatus(filters.status, status)
                    || !AgentFilters.containsQuery(filters.query, assignment.title, assignment.course)) {
                continue;
            }
            LocalDate due = assignment.dueAt == null ? null : assignment.dueAt.atZone(now.getZone()).toLocalDate();
            if (status == DeadlineStatus.SUBMITTED) {
                submitted.add(assignment);
            } else if (status == DeadlineStatus.OVERDUE) {
                overdue.add(assignment);
            } else if (due == null) {
                undated.add(assignment);
            } else if (now.toLocalDate().equals(due)) {
                today.add(assignment);
            } else {
                upcoming.add(assignment);
            }
        }
        binding.assignmentGroups.removeAllViews();
        addGroup(binding, activity, overdue, R.string.overdue, R.color.assignment_overdue_border, now);
        addGroup(binding, activity, today, R.string.assignment_today, R.color.assignment_today_border, now);
        addGroup(binding, activity, upcoming, R.string.assignment_upcoming, R.color.home_border, now);
        addGroup(binding, activity, undated, R.string.assignment_no_due, R.color.home_border, now);
        addGroup(binding, activity, submitted, R.string.submitted, R.color.home_border, now);
        renderEmpty(binding, model.cacheState().getValue(), snapshot, unknownCounts, filters);
    }

    private void renderEmpty(FragmentAssignmentsBinding binding, CacheState state,
            DashboardSnapshot snapshot, boolean permissionMissing, DashboardViewModel.Filters filters) {
        boolean noSnapshot = snapshot == null;
        boolean loading = noSnapshot && (state == null || state == CacheState.LOADING || state == CacheState.REFRESHING);
        boolean error = state == CacheState.ERROR && (noSnapshot || snapshot.assignments.isEmpty());
        boolean filtered = !filters.course.isEmpty() || !filters.query.trim().isEmpty()
                || filters.status != DeadlineStatus.ALL;
        boolean showEmpty = !loading && !permissionMissing && state != CacheState.SIGN_IN_REQUIRED
                && binding.assignmentGroups.getChildCount() == 0;
        binding.assignmentLoading.setVisibility(loading ? View.VISIBLE : View.GONE);
        binding.assignmentEmpty.setVisibility(showEmpty ? View.VISIBLE : View.GONE);
        binding.assignmentClearFilters.setVisibility(filtered && !error ? View.VISIBLE : View.GONE);
        if (showEmpty) {
            binding.assignmentEmptyTitle.setText(error ? R.string.assignment_empty_error
                    : filtered ? R.string.assignment_empty_filter_title : R.string.assignment_empty_title);
            binding.assignmentEmptyDetail.setText(error ? R.string.assignment_empty_error_detail
                    : filtered ? R.string.assignment_empty_filter_detail : R.string.assignment_empty_detail);
        }
    }

    private boolean matchesStatus(DeadlineStatus selected, DeadlineStatus status) {
        return selected == DeadlineStatus.ALL || selected == status
                || (selected == DeadlineStatus.PENDING && status == DeadlineStatus.DUE_SOON);
    }

    private void renderCounts(FragmentAssignmentsBinding binding, List<Assignment> assignments, ZonedDateTime now) {
        EnumMap<DeadlineStatus, Integer> counts = new EnumMap<>(DeadlineStatus.class);
        for (Assignment assignment : assignments) {
            counts.merge(DeadlineStatus.forAssignment(assignment, now.toInstant()), 1, Integer::sum);
        }
        NumberFormat number = NumberFormat.getIntegerInstance();
        binding.pendingCount.setText(number.format(counts.getOrDefault(DeadlineStatus.PENDING, 0)));
        binding.soonCount.setText(number.format(counts.getOrDefault(DeadlineStatus.DUE_SOON, 0)));
        binding.overdueCount.setText(number.format(counts.getOrDefault(DeadlineStatus.OVERDUE, 0)));
        binding.submittedCount.setText(number.format(counts.getOrDefault(DeadlineStatus.SUBMITTED, 0)));
    }

    private void addGroup(FragmentAssignmentsBinding binding, MainActivity activity, List<Assignment> group,
            int title, int border, ZonedDateTime now) {
        if (group.isEmpty()) {
            return;
        }
        TextView label = new TextView(requireContext());
        label.setTextAppearance(R.style.AgentU_Home_Section);
        label.setPadding(0, getResources().getDimensionPixelSize(R.dimen.home_section_gap), 0,
                getResources().getDimensionPixelSize(R.dimen.home_gap));
        label.setText(getString(R.string.assignment_group_count, getString(title), group.size()));
        if (title == R.string.overdue) {
            label.setTextColor(color(R.color.home_red_ink));
        }
        ViewCompat.setAccessibilityHeading(label, true);
        binding.assignmentGroups.addView(label);

        for (Assignment assignment : group) {
            RowAssignmentGroupedBinding row = RowAssignmentGroupedBinding.inflate(getLayoutInflater(), binding.assignmentGroups, false);
            DeadlineStatus status = DeadlineStatus.forAssignment(assignment, now.toInstant());
            row.rowCourse.setText(assignment.course);
            row.rowTitle.setText(assignment.title);
            row.rowDue.setText(deadlineText(assignment.dueAt, now, status));
            boolean late = status == DeadlineStatus.OVERDUE;
            boolean soon = status == DeadlineStatus.DUE_SOON;
            boolean done = status == DeadlineStatus.SUBMITTED;
            row.rowStatus.setText(late ? getString(R.string.overdue)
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
            String deadline = getString(R.string.assignment_due, AgentUi.dateTime(dueAt));
            return days == 0 ? deadline : getString(R.string.preview_detail, deadline,
                    getResources().getQuantityString(R.plurals.assignment_days_late, days, days));
        }
        if (due.toLocalDate().equals(today)) {
            return getString(R.string.assignment_today_due, time);
        }
        if (due.toLocalDate().equals(today.plusDays(1))) {
            return getString(R.string.assignment_tomorrow_due, time);
        }
        return getString(status == DeadlineStatus.SUBMITTED ? R.string.assignment_was_due
                : R.string.assignment_due, AgentUi.dateTime(dueAt));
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
            message = timestamp == null
                    ? getString(model.isRemote() ? R.string.assignment_classroom_subtitle : R.string.assignment_sample_subtitle)
                    : getString(model.isRemote() ? R.string.assignment_sync_time : R.string.sync_last, timestamp);
        }
        binding.syncSubtitle.setText(message);
        binding.assignmentSync.setEnabled(!busy);
    }

    private int color(int id) {
        return ContextCompat.getColor(requireContext(), id);
    }
}
