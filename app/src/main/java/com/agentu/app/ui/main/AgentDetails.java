package com.agentu.app.ui.main;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.StringRes;
import androidx.core.view.ViewCompat;
import androidx.fragment.app.Fragment;

import com.agentu.app.R;
import com.agentu.app.databinding.FragmentAgentDetailBinding;

public final class AgentDetails {
    private static final String RECORD_ID = "record_id";

    private AgentDetails() {
    }

    public static <T extends Fragment> T arguments(T fragment, String id) {
        Bundle args = new Bundle();
        args.putString(RECORD_ID, id);
        fragment.setArguments(args);
        return fragment;
    }

    public static String id(Fragment fragment) {
        Bundle args = fragment.getArguments();
        return args == null ? "" : args.getString(RECORD_ID, "");
    }

    public static FragmentAgentDetailBinding bind(Fragment fragment, View view, @StringRes int title) {
        FragmentAgentDetailBinding binding = FragmentAgentDetailBinding.bind(view);
        binding.toolbar.setTitle(title);
        ViewCompat.setAccessibilityHeading(binding.title, true);
        binding.toolbar.setNavigationOnClickListener(
                button -> fragment.requireActivity().getOnBackPressedDispatcher().onBackPressed());
        return binding;
    }

    public static void setSection(TextView heading, TextView body, @StringRes int label, String content) {
        heading.setText(label);
        ViewCompat.setAccessibilityHeading(heading, true);
        body.setText(content);
    }

    public static void showMissing(FragmentAgentDetailBinding binding) {
        binding.title.setText(R.string.record_missing);
        binding.subtitle.setText(null);
        binding.status.setText(null);
        binding.sections.setVisibility(View.GONE);
        binding.primaryAction.setVisibility(View.GONE);
        binding.secondaryAction.setVisibility(View.GONE);
    }
}
