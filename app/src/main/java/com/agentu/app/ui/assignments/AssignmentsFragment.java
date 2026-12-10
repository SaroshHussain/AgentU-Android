package com.agentu.app.ui.assignments;

import android.os.Bundle;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.agentu.app.MainActivity;
import com.agentu.app.R;
import com.agentu.app.adapter.AssignmentAdapter;
import com.agentu.app.data.model.DashboardSnapshot;
import com.agentu.app.databinding.FragmentAgentListBinding;
import com.agentu.app.ui.main.AgentListFragment;
import com.agentu.app.viewmodel.DashboardViewModel;
import android.content.res.ColorStateList;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.agentu.app.adapter.AssignmentAdapter.AssignmentRow;
import com.agentu.app.data.model.DashboardSnapshot.Assignment;
import com.agentu.app.data.model.DeadlineStatus;
import com.agentu.app.utils.AgentFilters;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class AssignmentsFragment extends AgentListFragment<AssignmentAdapter> {
    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedState) {
        bind(view, R.string.assignments, R.string.demo_assignments_summary, 0,
                R.string.no_assignments, true, true, null);
    }

    @Override
    protected DashboardViewModel.Filters filters(DashboardViewModel model) {
        return model.assignmentFilters;
    }

    @Override
    protected AssignmentAdapter createAdapter(MainActivity activity, DashboardViewModel model) {
        return new AssignmentAdapter();
    }

    @Override
    protected void render(FragmentAgentListBinding binding, AssignmentAdapter adapter, DashboardSnapshot data,
            DashboardViewModel.Filters filters) {
        Instant now = Instant.now();
        List<AssignmentRow> rows = new ArrayList<>();
        int overdue = 0;
        int soon = 0;
        int submitted = 0;
        for (Assignment assignment : data.assignments) {
            if (!AgentFilters.matchesCourse(filters.course, assignment.course)) {
                continue;
            }
            DeadlineStatus status = DeadlineStatus.forAssignment(assignment, now);
            if (status == DeadlineStatus.OVERDUE) {
                overdue++;
            } else if (status == DeadlineStatus.DUE_SOON) {
                soon++;
            } else if (status == DeadlineStatus.SUBMITTED) {
                submitted++;
            }
            if (filters.status == DeadlineStatus.ALL || filters.status == status) {
                rows.add(new AssignmentRow(assignment, status));
            }
        }
        rows.sort(Comparator.comparing((AssignmentRow row) -> row.assignment.dueAt,
                Comparator.nullsLast(Comparator.naturalOrder())));
        binding.overdueCount.setText(getString(R.string.due_summary, overdue));
        binding.soonCount.setText(getString(R.string.soon_summary, soon));
        binding.submittedCount.setText(getString(R.string.submitted_summary, submitted));
        tint(binding.overdueCount, R.color.deadline_red_surface, R.color.deadline_red_text);
        tint(binding.soonCount, R.color.amber_soft, R.color.amber_ink);
        tint(binding.submittedCount, R.color.green_soft, R.color.green_ink);
        adapter.submitList(rows);
        showEmpty(binding, rows.isEmpty());
    }

    private void tint(TextView view, int background, int text) {
        view.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(requireContext(), background)));
        view.setTextColor(ContextCompat.getColor(requireContext(), text));
    }
}
