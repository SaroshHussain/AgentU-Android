package com.agentu.app.ui.jobs;

import android.os.Bundle;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.agentu.app.MainActivity;
import com.agentu.app.R;
import com.agentu.app.adapter.JobAdapter;
import com.agentu.app.data.model.DashboardSnapshot;
import com.agentu.app.databinding.FragmentAgentListBinding;
import com.agentu.app.ui.main.AgentListFragment;
import com.agentu.app.viewmodel.DashboardViewModel;
import com.agentu.app.data.model.DashboardSnapshot.Job;
import com.agentu.app.utils.AgentFilters;

import java.util.List;
import java.util.stream.Collectors;

public final class JobsFragment extends AgentListFragment<JobAdapter> {
    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedState) {
        bind(view, R.string.job_discovery, R.string.demo_jobs_summary, R.string.job_search,
                R.string.no_jobs, false, false, null);
    }

    @Override
    protected DashboardViewModel.Filters filters(DashboardViewModel model) {
        return model.jobFilters;
    }

    @Override
    protected JobAdapter createAdapter(MainActivity activity, DashboardViewModel model) {
        return new JobAdapter(id -> activity.openDetail(JobDetailsFragment.create(id)));
    }

    @Override
    protected void refresh(DashboardViewModel model) {
        model.refreshJobs();
    }

    @Override
    protected void render(FragmentAgentListBinding binding, JobAdapter adapter, DashboardSnapshot data,
            DashboardViewModel.Filters filters) {
        List<Job> jobs = data.jobs.stream()
                .filter(job -> AgentFilters.containsQuery(filters.query, job.title, job.company))
                .collect(Collectors.toList());
        adapter.submitList(jobs);
        showEmpty(binding, jobs.isEmpty());
    }
}
