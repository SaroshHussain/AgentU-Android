package com.agentu.app.ui.main;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.core.view.ViewCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.agentu.app.MainActivity;
import com.agentu.app.R;
import com.agentu.app.data.model.DashboardSnapshot;
import com.agentu.app.data.model.DeadlineStatus;
import com.agentu.app.databinding.FragmentAgentListBinding;
import com.agentu.app.utils.AgentUi;
import com.agentu.app.viewmodel.DashboardViewModel;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

public abstract class AgentListFragment<A extends RecyclerView.Adapter<?>> extends Fragment {
    protected AgentListFragment() {
        super(R.layout.fragment_agent_list);
    }

    protected abstract DashboardViewModel.Filters filters(DashboardViewModel model);
    protected abstract A createAdapter(MainActivity activity, DashboardViewModel model);
    protected abstract void render(FragmentAgentListBinding binding, A adapter,
            DashboardSnapshot data, DashboardViewModel.Filters filters);

    protected final void bind(View view, @StringRes int title, @StringRes int intro, @StringRes int search,
            @StringRes int empty, boolean hasCourse, boolean hasStatus, @Nullable Runnable generate) {
        FragmentAgentListBinding binding = FragmentAgentListBinding.bind(view);
        MainActivity activity = (MainActivity) requireActivity();
        DashboardViewModel model = new ViewModelProvider(activity).get(DashboardViewModel.class);
        DashboardViewModel.Filters filters = filters(model);
        binding.title.setText(title);
        ViewCompat.setAccessibilityHeading(binding.title, true);
        binding.intro.setText(intro);
        binding.intro.setVisibility(model.isRemote() ? View.GONE : View.VISIBLE);
        binding.empty.setText(empty);
        binding.summaries.setVisibility(hasStatus ? View.VISIBLE : View.GONE);
        binding.courseField.setVisibility(hasCourse ? View.VISIBLE : View.GONE);
        binding.statusField.setVisibility(hasStatus ? View.VISIBLE : View.GONE);
        binding.searchField.setVisibility(search == 0 ? View.GONE : View.VISIBLE);
        A adapter = createAdapter(activity, model);
        adapter.setStateRestorationPolicy(RecyclerView.Adapter.StateRestorationPolicy.PREVENT_WHEN_EMPTY);
        binding.results.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.results.setAdapter(adapter);
        Runnable update = () -> {
            DashboardSnapshot data = model.dashboard().getValue();
            if (data != null) {
                render(binding, adapter, data, filters);
            }
        };
        if (search != 0) {
            binding.searchField.setHint(search);
            binding.search.setText(filters.query);
            binding.search.addTextChangedListener(new TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {
                    filters.query = s.toString();
                    update.run();
                }

                @Override
                public void afterTextChanged(Editable editable) {}
            });
        }
        if (hasCourse) {
            List<String> courses = model.courses();
            List<String> options = new ArrayList<>();
            options.add(getString(R.string.all_courses));
            options.addAll(courses);
            AgentUi.dropdown(binding.course, options);
            binding.course.setText(filters.course.isEmpty() ? options.get(0) : filters.course, false);
            binding.course.setOnItemClickListener((parent, item, position, rowId) -> {
                filters.course = position == 0 ? "" : courses.get(position - 1);
                update.run();
            });
        }
        if (hasStatus) {
            List<DeadlineStatus> statuses = Arrays.asList(DeadlineStatus.values());
            AgentUi.dropdown(binding.status, statuses.stream()
                    .map(status -> getString(AgentUi.statusLabel(status))).collect(Collectors.toList()));
            binding.status.setText(getString(AgentUi.statusLabel(filters.status)), false);
            binding.status.setOnItemClickListener((parent, item, position, rowId) -> {
                filters.status = statuses.get(position);
                update.run();
            });
        }
        if (generate == null) {
            binding.action.setOnClickListener(button -> refresh(model));
        } else {
            binding.action.setText(R.string.generate_notes);
            binding.action.setOnClickListener(button -> generate.run());
        }
        model.dashboard().observe(getViewLifecycleOwner(), data -> render(binding, adapter, data, filters));
    }

    protected void refresh(DashboardViewModel model) {
        model.refresh();
    }

    protected final void showEmpty(FragmentAgentListBinding binding, boolean empty) {
        binding.empty.setVisibility(empty ? View.VISIBLE : View.GONE);
        binding.results.setVisibility(empty ? View.GONE : View.VISIBLE);
    }
}
