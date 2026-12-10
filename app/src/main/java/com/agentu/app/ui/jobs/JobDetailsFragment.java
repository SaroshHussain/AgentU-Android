package com.agentu.app.ui.jobs;

import android.os.Bundle;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.agentu.app.R;
import com.agentu.app.data.model.DashboardSnapshot.Job;
import com.agentu.app.databinding.FragmentAgentDetailBinding;
import com.agentu.app.ui.main.AgentDetails;
import com.agentu.app.utils.AgentUi;
import com.agentu.app.viewmodel.DashboardViewModel;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

public final class JobDetailsFragment extends Fragment {
    public JobDetailsFragment() {
        super(R.layout.fragment_agent_detail);
    }

    public static JobDetailsFragment create(String id) {
        return AgentDetails.arguments(new JobDetailsFragment(), id);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedState) {
        FragmentAgentDetailBinding binding = AgentDetails.bind(this, view, R.string.job_details);
        DashboardViewModel model = new ViewModelProvider(requireActivity()).get(DashboardViewModel.class);
        model.dashboard().observe(getViewLifecycleOwner(), data -> {
            Job job = data.jobs.stream().filter(item -> item.id.equals(AgentDetails.id(this))).findFirst().orElse(null);
            if (job == null) {
                AgentDetails.showMissing(binding);
                return;
            }
            binding.title.setText(job.title);
            binding.subtitle.setText(getString(R.string.preview_detail, job.company, job.location));
            binding.status.setText(job.type);
            AgentDetails.setSection(binding.heading1, binding.section1, model.isRemote() ? R.string.ai_summary_live : R.string.ai_summary, job.summary);
            AgentDetails.setSection(binding.heading2, binding.section2, R.string.requirements, job.skills);
            AgentDetails.setSection(binding.heading3, binding.section3,
                    model.isRemote() ? R.string.original_email_live : R.string.original_email,
                    getString(R.string.demo_email_date, AgentUi.dateTime(job.receivedAt)));
            ((View) binding.heading4.getParent()).setVisibility(View.GONE);
            ((View) binding.heading5.getParent()).setVisibility(View.GONE);
            binding.primaryAction.setOnClickListener(button ->
                    AgentUi.openHttps(requireContext(), job.applyUrl, R.string.no_application_link));
            binding.secondaryAction.setOnClickListener(button ->
                    new MaterialAlertDialogBuilder(requireContext()).setTitle(model.isRemote() ? R.string.original_email_live : R.string.original_email)
                            .setMessage(job.email).setPositiveButton(R.string.ok, null).show());
        });
    }
}
