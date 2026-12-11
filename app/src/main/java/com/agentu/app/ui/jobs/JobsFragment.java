package com.agentu.app.ui.jobs;

import android.os.Bundle;
import android.text.format.DateUtils;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.ViewCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.agentu.app.MainActivity;
import com.agentu.app.R;
import com.agentu.app.adapter.JobAdapter;
import com.agentu.app.data.model.DashboardSnapshot;
import com.agentu.app.data.model.DashboardSnapshot.Job;
import com.agentu.app.databinding.FragmentJobsBinding;
import com.agentu.app.utils.AgentFilters;
import com.agentu.app.viewmodel.DashboardViewModel;
import com.agentu.app.viewmodel.DashboardViewModel.CacheState;
import com.google.android.material.chip.Chip;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

public final class JobsFragment extends Fragment {
    private static final String[] CATEGORIES = {"", "internship", "fulltime", "parttime", "remote"};
    private static final int[] LABELS = {R.string.jobs_filter_all, R.string.jobs_filter_intern,
            R.string.jobs_filter_full, R.string.jobs_filter_part, R.string.jobs_filter_remote};

    public JobsFragment() {
        super(R.layout.fragment_jobs);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedState) {
        FragmentJobsBinding binding = FragmentJobsBinding.bind(view);
        MainActivity activity = (MainActivity) requireActivity();
        DashboardViewModel model = new ViewModelProvider(activity).get(DashboardViewModel.class);
        DashboardViewModel.Filters filters = model.jobFilters;
        JobAdapter adapter = new JobAdapter(id -> activity.openDetail(JobDetailsFragment.create(id)), model.isRemote());
        adapter.setStateRestorationPolicy(RecyclerView.Adapter.StateRestorationPolicy.PREVENT_WHEN_EMPTY);
        binding.results.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.results.setAdapter(adapter);
        ViewCompat.setAccessibilityHeading(binding.matchesTitle, true);
        bindHeader(binding, activity, model);

        // Normalize selections saved by the previous version's dropdown.
        String savedCategory = normalize(filters.category);
        int selected = 0;
        for (int i = 0; i < LABELS.length; i++) {
            Chip chip = (Chip) getLayoutInflater().inflate(R.layout.view_assignment_chip, binding.categories, false);
            chip.setId(View.generateViewId());
            chip.setSaveEnabled(false);
            chip.setText(LABELS[i]);
            binding.categories.addView(chip);
            if (CATEGORIES[i].equals(savedCategory) || (i == 1 && savedCategory.contains("intern"))) {
                selected = i;
            }
        }
        filters.category = CATEGORIES[selected];
        binding.categories.check(binding.categories.getChildAt(selected).getId());
        Runnable update = () -> {
            DashboardSnapshot snapshot = model.dashboard().getValue();
            if (snapshot == null) {
                return;
            }
            List<Job> matches = snapshot.jobs.stream()
                    .filter(job -> matchesCategory(job, filters.category))
                    .filter(job -> AgentFilters.containsQuery(filters.query, value(job.title), value(job.company), value(job.location)))
                    .sorted(Comparator.comparing((Job job) -> job.receivedAt,
                            Comparator.nullsLast(Comparator.reverseOrder())))
                    .collect(Collectors.toList());
            int count = matches.size();
            binding.jobsOrderRow.setVisibility(View.VISIBLE);
            binding.matchCount.setText(getResources().getQuantityString(R.plurals.jobs_discovered, count, count));
            adapter.submitList(matches);
            binding.empty.setVisibility(matches.isEmpty() ? View.VISIBLE : View.GONE);
        };
        binding.categories.setOnCheckedStateChangeListener((group, ids) -> {
            if (!ids.isEmpty()) {
                filters.category = CATEGORIES[group.indexOfChild(group.findViewById(ids.get(0)))];
                update.run();
            }
        });
        binding.search.setText(filters.query);
        binding.search.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                filters.query = s.toString();
                update.run();
            }
            @Override public void afterTextChanged(android.text.Editable value) {}
        });
        model.dashboard().observe(getViewLifecycleOwner(), snapshot -> {
            update.run();
            renderSync(binding, activity, model);
        });
        model.cacheState().observe(getViewLifecycleOwner(), state -> renderSync(binding, activity, model));
        activity.connectivity().observe(getViewLifecycleOwner(), online -> renderSync(binding, activity, model));
        renderSync(binding, activity, model);
    }

    private void bindHeader(FragmentJobsBinding binding, MainActivity activity, DashboardViewModel model) {
        int student = model.isRemote() ? R.string.live_student : R.string.demo_student;
        binding.profile.setText(model.isRemote() ? getString(student).substring(0, 1) : getString(R.string.avatar_initials));
        activity.bindNotificationBell(binding.notifications, getViewLifecycleOwner());
        binding.profile.setOnClickListener(avatar -> activity.openProfile());
        binding.refreshJobs.setOnClickListener(button -> {
            if (model.dashboard().getValue() == null) {
                model.retryCache();
            } else {
                model.refreshJobs();
            }
        });
    }

    private void renderSync(FragmentJobsBinding binding, MainActivity activity, DashboardViewModel model) {
        CacheState state = model.cacheState().getValue();
        boolean busy = state == CacheState.LOADING || state == CacheState.REFRESHING;
        boolean offline = Boolean.FALSE.equals(activity.connectivity().getValue());
        DashboardSnapshot snapshot = model.dashboard().getValue();
        String message;
        if (busy) {
            message = getString(state == CacheState.LOADING ? R.string.loading_cache
                    : model.isRemote() ? R.string.refreshing_backend : R.string.refreshing_cache);
        } else if (offline) {
            message = getString(model.isRemote() ? R.string.offline_backend : R.string.offline_cache);
        } else if (state == CacheState.ERROR) {
            message = getString(model.isRemote() ? R.string.backend_error_retry : R.string.cache_error_retry);
        } else {
            String source = getString(model.isRemote() ? R.string.jobs_gmail_inbox : R.string.jobs_demo_inbox);
            message = snapshot == null || snapshot.refreshedAt == null
                    ? getString(R.string.jobs_sync_no_time, source)
                    : getString(R.string.jobs_sync_ready, source, DateUtils.getRelativeTimeSpanString(
                            snapshot.refreshedAt.toEpochMilli(), System.currentTimeMillis(),
                            DateUtils.MINUTE_IN_MILLIS, DateUtils.FORMAT_ABBREV_RELATIVE));
        }
        binding.refreshJobs.setEnabled(!busy);
        binding.refreshJobs.setText(message);
        binding.refreshJobs.setContentDescription(busy ? message : getString(R.string.jobs_sync_action, message));
    }

    private static String value(String text) {
        return text == null ? "" : text;
    }

    private static boolean matchesCategory(Job job, String category) {
        String type = normalize(job.type);
        switch (category) {
            case "internship": return type.contains("intern");
            case "remote": return type.contains("remote") || normalize(job.location).contains("remote");
            case "fulltime":
            case "parttime": return type.contains(category);
            default: return true;
        }
    }

    private static String normalize(String value) {
        return value == null ? "" : value.toLowerCase(Locale.ROOT).replaceAll("[^a-z]", "");
    }
}
