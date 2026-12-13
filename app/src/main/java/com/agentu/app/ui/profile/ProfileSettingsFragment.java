package com.agentu.app.ui.profile;

import android.Manifest;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.ViewCompat;
import androidx.fragment.app.Fragment;

import com.agentu.app.BuildConfig;
import com.agentu.app.MainActivity;
import com.agentu.app.R;
import com.agentu.app.data.local.UserPreferences;
import com.agentu.app.data.remote.BackendConfig;
import com.agentu.app.data.remote.RemoteSession;
import com.agentu.app.databinding.FragmentProfileSettingsBinding;
import com.agentu.app.notifications.DeviceRegistration;
import com.agentu.app.notifications.ReminderNotifications;
import com.agentu.app.utils.AgentUi;
import com.agentu.app.utils.HoverAlertDialogBuilder;

import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;

public final class ProfileSettingsFragment extends Fragment {
    private static final String GOOGLE_SCOPE = "https://www.googleapis.com/auth/";

    private final ActivityResultLauncher<String> notificationPermission = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) {
                    DeviceRegistration.sync(requireContext());
                }
                updateReminderDescription();
            });

    public ProfileSettingsFragment() {
        super(R.layout.fragment_profile_settings);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        FragmentProfileSettingsBinding binding = FragmentProfileSettingsBinding.bind(view);
        MainActivity activity = (MainActivity) requireActivity();
        UserPreferences preferences = new UserPreferences(activity);
        RemoteSession remote = RemoteSession.active();

        ViewCompat.setAccessibilityHeading(binding.profileHeading, true);
        ViewCompat.setAccessibilityHeading(binding.servicesHeading, true);
        ViewCompat.setAccessibilityHeading(binding.preferencesHeading, true);
        binding.profileBack.setOnClickListener(button -> activity.getOnBackPressedDispatcher().onBackPressed());
        bindIdentity(binding, remote);
        bindConnections(binding, remote);

        binding.autoSyncSwitch.setEnabled(false);
        binding.reminderSwitch.setChecked(preferences.remindersEnabled());
        binding.reminderSwitch.setOnCheckedChangeListener((button, enabled) -> {
            activity.setDeadlineRemindersEnabled(enabled);
            if (enabled && Build.VERSION.SDK_INT >= 33 && !ReminderNotifications.hasPermission(activity)
                    && (!preferences.notificationPermissionRequested()
                    || shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS))) {
                preferences.rememberNotificationPermissionRequest();
                notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS);
            }
            updateReminderDescription();
        });

        binding.privacyRow.setOnClickListener(button -> showPrivacy(remote != null));
        binding.profileSignOut.setOnClickListener(button -> new HoverAlertDialogBuilder(activity)
                .setMessage(R.string.profile_sign_out_message)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.profile_sign_out, (dialog, which) -> activity.signOut())
                .show());
        binding.profileVersion.setText(getString(R.string.profile_version, BuildConfig.VERSION_NAME));
        updateReminderDescription();
    }

    @Override
    public void onResume() {
        super.onResume();
        updateReminderDescription();
    }

    private void bindIdentity(FragmentProfileSettingsBinding binding, @Nullable RemoteSession remote) {
        if (remote == null) {
            binding.profileName.setText(R.string.demo_student);
            binding.profileAvatar.setText(R.string.avatar_initials);
            binding.profileUniversity.setText(R.string.profile_demo_identity);
            return;
        }
        String name = remote.displayName();
        String email = remote.email();
        binding.profileName.setText(name == null || name.trim().isEmpty() ? getString(R.string.live_student) : name);
        binding.profileEmail.setText(email == null || email.trim().isEmpty()
                ? getString(R.string.profile_email_unknown) : email);
        binding.profileUniversity.setText(R.string.profile_university_unknown);
        String avatarSource = name != null && !name.trim().isEmpty() ? name
                : email != null && !email.trim().isEmpty() ? email : getString(R.string.live_student);
        String[] words = avatarSource.trim().split("\\s+");
        String initials = initial(words[0]);
        if (words.length > 1) {
            initials += initial(words[words.length - 1]);
        }
        binding.profileAvatar.setText(initials.toUpperCase(Locale.getDefault()));
    }

    private static String initial(String word) {
        return word.substring(0, Character.charCount(word.codePointAt(0)));
    }

    private void bindConnections(FragmentProfileSettingsBinding binding, @Nullable RemoteSession remote) {
        BackendConfig config = remote == null ? null : BackendConfig.configured();
        binding.classroomStatus.setText(remote != null && BackendConfig.hasClassroomAccess(remote.grantedScopes())
                ? R.string.connect_granted : R.string.connect_unverified);
        bindStatus(binding.gmailStatus, remote, config, scope -> scope.equals(GOOGLE_SCOPE + "gmail.readonly")
                || scope.equals(GOOGLE_SCOPE + "gmail.modify") || scope.equals("https://mail.google.com/"));
        bindStatus(binding.driveStatus, remote, config, scope -> scope.equals(GOOGLE_SCOPE + "drive")
                || scope.equals(GOOGLE_SCOPE + "drive.file"));
    }

    private void bindStatus(TextView status, @Nullable RemoteSession remote, @Nullable BackendConfig config,
            Predicate<String> belongsToService) {
        List<String> granted = remote == null ? java.util.Collections.emptyList() : remote.grantedScopes();
        boolean connected = config != null && config.googleScopes().stream().anyMatch(belongsToService)
                && config.googleScopes().stream().filter(belongsToService).allMatch(granted::contains);
        status.setText(connected ? R.string.connect_granted : R.string.connect_unverified);
    }

    private void updateReminderDescription() {
        View view = getView();
        if (view != null) {
            FragmentProfileSettingsBinding binding = FragmentProfileSettingsBinding.bind(view);
            boolean blocked = binding.reminderSwitch.isChecked() && !ReminderNotifications.hasPermission(requireContext());
            binding.reminderDescription.setText(blocked
                    ? R.string.profile_reminders_blocked : R.string.profile_reminder_description);
        }
    }

    private void showPrivacy(boolean hasGoogleSession) {
        HoverAlertDialogBuilder dialog = new HoverAlertDialogBuilder(requireContext());
        dialog.setTitle(R.string.profile_privacy)
                .setMessage(R.string.profile_privacy_message)
                .setNegativeButton(R.string.ok, null)
                .setNeutralButton(R.string.profile_notification_settings, (prompt, which) -> startActivity(
                        new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                .putExtra(Settings.EXTRA_APP_PACKAGE, requireContext().getPackageName())));
        if (hasGoogleSession) {
            dialog.setPositiveButton(R.string.profile_google_permissions, (prompt, which) ->
                    AgentUi.openHttps(requireContext(), "https://myaccount.google.com/connections",
                            R.string.profile_google_unavailable));
        }
        dialog.show();
    }
}
