package com.agentu.app.ui.assignments;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleOwner;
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

import java.io.IOException;
import java.text.NumberFormat;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

public final class AssignmentsFragment extends Fragment {
    private static final OkHttpClient PHOTO_CLIENT = new OkHttpClient.Builder()
            .callTimeout(8, TimeUnit.SECONDS)
            .followRedirects(false)
            .build();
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
        RemoteSession session = RemoteSession.active();
        boolean missingCoursework = session != null && !BackendConfig.hasClassroomAccess(session.grantedScopes());
        binding.classroomPermission.setVisibility(missingCoursework ? View.VISIBLE : View.GONE);
        binding.connectCoursework.setVisibility(missingCoursework ? View.VISIBLE : View.GONE);
        binding.connectCoursework.setOnClickListener(button -> startActivity(
                new Intent(activity, LoginActivity.class).putExtra(LoginActivity.REVIEW_CONNECTIONS, true)));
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
        RemoteSession session = remote ? RemoteSession.active() : null;
        String name = session == null ? null : session.displayName();
        String initials = remote ? getString(R.string.live_student) : getString(R.string.avatar_initials);
        if (remote) {
            String label = name == null || name.trim().isEmpty() ? initials : name.trim();
            initials = label.substring(0, label.offsetByCodePoints(0, 1)).toUpperCase(Locale.getDefault());
        }
        binding.profileInitials.setText(initials);
        LifecycleOwner owner = getViewLifecycleOwner();
        if (session != null && session.photoUrl() != null) {
            Handler main = new Handler(Looper.getMainLooper());
            CompletableFuture.supplyAsync(() -> loadProfilePhoto(session.photoUrl())).thenAccept(photo -> {
                if (photo != null) {
                    main.post(() -> {
                        if (owner.getLifecycle().getCurrentState() != Lifecycle.State.DESTROYED
                                && RemoteSession.active() == session) {
                            binding.profilePhoto.setImageBitmap(photo);
                            binding.profilePhoto.setVisibility(View.VISIBLE);
                            binding.profileInitials.setVisibility(View.GONE);
                        }
                    });
                }
            });
        }
        activity.bindNotificationBell(binding.notifications, owner);
        binding.profile.setOnClickListener(avatar -> activity.openProfile());
    }

    private static Bitmap loadProfilePhoto(String rawUrl) {
        HttpUrl url = HttpUrl.parse(rawUrl);
        if (url == null || !url.isHttps() || !url.host().endsWith(".googleusercontent.com")
                || !url.username().isEmpty() || !url.password().isEmpty()) {
            return null;
        }
        try (Response response = PHOTO_CLIENT.newCall(new Request.Builder().url(url).build()).execute()) {
            if (!response.isSuccessful() || response.body() == null) {
                return null;
            }
            int limit = 512 * 1024;
            byte[] data = response.peekBody(limit + 1L).bytes();
            return data.length > limit ? null : BitmapFactory.decodeByteArray(data, 0, data.length);
        } catch (IOException ignored) {
            return null;
        }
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
        Set<String> courses = new LinkedHashSet<>(model.activeCourses());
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
        boolean unknownCounts = binding.classroomPermission.getVisibility() == View.VISIBLE
                && (snapshot == null || snapshot.assignments.isEmpty());
        renderCounts(binding, assignments, now, unknownCounts);

        List<Assignment> overdue = new ArrayList<>();
        List<Assignment> today = new ArrayList<>();
        List<Assignment> upcoming = new ArrayList<>();
        List<Assignment> submitted = new ArrayList<>();
        List<Assignment> undated = new ArrayList<>();
        for (Assignment assignment : assignments) {
            DeadlineStatus status = DeadlineStatus.forAssignment(assignment, now.toInstant());
            if (!matchesStatus(filters.status, status)) {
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
        binding.assignmentEmpty.setVisibility(!unknownCounts && snapshot != null && binding.assignmentGroups.getChildCount() == 0
                ? View.VISIBLE : View.GONE);
    }

    private boolean matchesStatus(DeadlineStatus selected, DeadlineStatus status) {
        return selected == DeadlineStatus.ALL || selected == status
                || (selected == DeadlineStatus.PENDING && status == DeadlineStatus.DUE_SOON);
    }

    private void renderCounts(FragmentAssignmentsBinding binding, List<Assignment> assignments, ZonedDateTime now, boolean unknownCounts) {
        EnumMap<DeadlineStatus, Integer> counts = new EnumMap<>(DeadlineStatus.class);
        for (Assignment assignment : assignments) {
            counts.merge(DeadlineStatus.forAssignment(assignment, now.toInstant()), 1, Integer::sum);
        }
        NumberFormat number = NumberFormat.getIntegerInstance();
        binding.pendingCount.setText(unknownCounts ? getString(R.string.assignment_count_unavailable)
                : number.format(counts.getOrDefault(DeadlineStatus.PENDING, 0)));
        binding.soonCount.setText(unknownCounts ? getString(R.string.assignment_count_unavailable)
                : number.format(counts.getOrDefault(DeadlineStatus.DUE_SOON, 0)));
        binding.overdueCount.setText(unknownCounts ? getString(R.string.assignment_count_unavailable)
                : number.format(counts.getOrDefault(DeadlineStatus.OVERDUE, 0)));
        binding.submittedCount.setText(unknownCounts ? getString(R.string.assignment_count_unavailable)
                : number.format(counts.getOrDefault(DeadlineStatus.SUBMITTED, 0)));
    }

    private void addGroup(FragmentAssignmentsBinding binding, MainActivity activity, List<Assignment> group,
            int title, int border, ZonedDateTime now) {
        if (group.isEmpty()) {
            return;
        }
        TextView label = new TextView(requireContext());
        label.setTextAppearance(R.style.AgentU_Assignments_Group);
        label.setText(getString(R.string.assignment_group_count, getString(title), group.size()));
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
