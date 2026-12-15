package com.agentu.app.ui.auth;

import android.content.res.ColorStateList;
import android.view.View;

import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;

import com.agentu.app.R;
import com.agentu.app.data.remote.BackendConfig;
import com.agentu.app.databinding.ActivityConnectionsBinding;
import com.agentu.app.databinding.RowConnectionBinding;
import com.agentu.app.utils.SystemBars;

import java.util.Collections;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Collectors;

final class ConnectAccountsScreen {
    private static final String GOOGLE_SCOPE = "https://www.googleapis.com/auth/";
    private final LoginActivity activity;
    private final ActivityConnectionsBinding binding;
    private final List<String> configuredScopes;
    private final boolean preview;
    private final Runnable requestAccess;
    private final Runnable requestCoursework;

    ConnectAccountsScreen(LoginActivity activity, BackendConfig backend, boolean preview,
            Runnable back, Runnable requestAccess, Runnable requestCoursework, Runnable continueToDashboard) {
        this.activity = activity;
        this.preview = preview;
        this.requestAccess = requestAccess;
        this.requestCoursework = requestCoursework;
        configuredScopes = backend == null ? Collections.emptyList() : backend.googleScopes();
        binding = ActivityConnectionsBinding.inflate(activity.getLayoutInflater());
        activity.setContentView(binding.getRoot());
        activity.getWindow().setBackgroundDrawableResource(R.color.home_ivory);
        SystemBars.apply(activity.getWindow(), binding.getRoot(), null);
        WindowCompat.getInsetsController(activity.getWindow(), binding.getRoot()).setAppearanceLightStatusBars(true);
        ViewCompat.setAccessibilityHeading(binding.connectionHeading, true);
        binding.previewNotice.setVisibility(preview ? View.VISIBLE : View.GONE);
        binding.appHeader.show(R.string.header_connect_accounts, false, view -> back.run());
        binding.proceed.setOnClickListener(view -> continueToDashboard.run());
        setup(binding.classroom, R.drawable.ic_connection_classroom, R.string.connect_classroom, R.string.connect_classroom_detail);
        setup(binding.gmail, R.drawable.ic_connection_mail, R.string.connect_gmail, R.string.connect_gmail_detail);
        setup(binding.drive, R.drawable.ic_connection_drive, R.string.connect_drive, R.string.connect_drive_detail);
    }

    private void setup(RowConnectionBinding row, int icon, int title, int description) {
        row.serviceIcon.setImageResource(icon);
        row.serviceTitle.setText(title);
        row.serviceDescription.setText(description);
    }

    void render(List<String> grantedScopes, boolean busy, boolean failed) {
        renderService(binding.classroom, grantedScopes, scope -> scope.startsWith(GOOGLE_SCOPE + "classroom."), false, busy);
        boolean courseworkMissing = BackendConfig.hasCourseAccess(grantedScopes)
                && !BackendConfig.hasClassroomAccess(grantedScopes);
        if (courseworkMissing) {
            binding.classroom.serviceStatus.setText(R.string.connect_classroom_partial);
            binding.classroom.getRoot().setOnClickListener(busy ? null : view -> requestCoursework.run());
            binding.classroom.getRoot().setClickable(!busy);
            binding.classroom.getRoot().setFocusable(!busy);
        }
        binding.classroom.serviceDescription.setText(courseworkMissing
                ? R.string.connect_classroom_coursework_missing : R.string.connect_classroom_detail);
        renderService(binding.gmail, grantedScopes, scope -> scope.equals(GOOGLE_SCOPE + "gmail.readonly")
                || scope.equals(GOOGLE_SCOPE + "gmail.modify") || scope.equals("https://mail.google.com/"), true, busy);
        renderService(binding.drive, grantedScopes, scope -> scope.equals(GOOGLE_SCOPE + "drive")
                || scope.equals(GOOGLE_SCOPE + "drive.file"), false, busy);
        binding.appHeader.setBackEnabled(!busy);
        binding.proceed.setEnabled(!busy);
        binding.connectionFeedback.setVisibility(busy || failed ? View.VISIBLE : View.GONE);
        binding.connectionFeedback.setText(busy ? R.string.opening_google
                : preview ? R.string.welcome_sign_in_error : R.string.welcome_google_error);
    }

    private void renderService(RowConnectionBinding row, List<String> granted, Predicate<String> belongsToService,
            boolean gmail, boolean busy) {
        List<String> required = configuredScopes.stream().filter(belongsToService).collect(Collectors.toList());
        boolean configured = !required.isEmpty();
        boolean connected = configured && required.stream().allMatch(scope -> granted.contains(scope)
                || (BackendConfig.isCourseworkScope(scope) && BackendConfig.hasCourseworkScope(granted)));
        boolean needsAccess = configured && !connected;
        int label = connected ? R.string.connect_granted
                : preview ? R.string.connect_unverified
                : !configured ? R.string.connect_unavailable
                : gmail ? R.string.connect_required : R.string.connect_request;
        boolean highlight = gmail && needsAccess;
        row.serviceStatus.setText(label);
        row.serviceStatus.setTextColor(color(highlight ? R.color.connect_permission_ink : R.color.welcome_forest));
        row.serviceStatus.setBackgroundTintList(ColorStateList.valueOf(color(highlight
                ? R.color.connect_permission_surface : connected ? R.color.connect_granted_surface : R.color.welcome_sage)));
        row.serviceIcon.setBackgroundTintList(ColorStateList.valueOf(color(gmail
                ? R.color.connect_permission_surface : R.color.connect_granted_surface)));
        row.getRoot().setStrokeColor(color(highlight ? R.color.connect_permission_outline : R.color.welcome_outline));
        row.getRoot().setRippleColor(ColorStateList.valueOf(color(R.color.connect_ripple)));

        row.grant.setVisibility(gmail && (needsAccess || preview) ? View.VISIBLE : View.GONE);
        row.grant.setEnabled(needsAccess && !busy);
        row.grant.setOnClickListener(view -> requestAccess.run());
        boolean cardAction = !gmail && needsAccess && !busy;
        row.getRoot().setOnClickListener(cardAction ? view -> requestAccess.run() : null);
        row.getRoot().setClickable(cardAction);
        row.getRoot().setFocusable(cardAction);
    }

    private int color(int resource) {
        return ContextCompat.getColor(activity, resource);
    }
}
