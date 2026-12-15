package com.agentu.app.ui.main;

import android.content.Context;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.widget.FrameLayout;

import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.lifecycle.LifecycleOwner;

import com.agentu.app.R;
import com.agentu.app.databinding.ViewAppHeaderBinding;
import com.agentu.app.utils.ProfileAvatar;

public final class AppHeader extends FrameLayout {
    private final ViewAppHeaderBinding binding;

    public AppHeader(Context context, AttributeSet attrs) {
        super(context, attrs);
        binding = ViewAppHeaderBinding.inflate(LayoutInflater.from(context), this, true);
        ViewCompat.setAccessibilityHeading(binding.headerTitle, true);
    }

    public void show(@StringRes int title, boolean workspaceActions, @Nullable OnClickListener back) {
        binding.headerTitle.setText(title);
        binding.brand.setVisibility(back == null ? VISIBLE : GONE);
        binding.back.setVisibility(back == null ? GONE : VISIBLE);
        binding.back.setOnClickListener(back);
        binding.notifications.setVisibility(workspaceActions ? VISIBLE : GONE);
        binding.profile.setVisibility(workspaceActions ? VISIBLE : GONE);
    }

    public void setBackEnabled(boolean enabled) {
        binding.back.setEnabled(enabled);
    }

    public void bindWorkspaceActions(LifecycleOwner owner, String initials, OnClickListener profile,
            OnClickListener notifications, OnLongClickListener reminders) {
        ProfileAvatar.bind(binding.profileInitials, binding.profilePhoto, initials, owner);
        binding.profile.setOnClickListener(profile);
        binding.notifications.setOnClickListener(notifications);
        binding.notifications.setOnLongClickListener(reminders);
    }

    public void setNotificationsUnread(boolean unread) {
        binding.notifications.setIconResource(unread ? R.drawable.ic_bell_unread : R.drawable.ic_bell);
        binding.notifications.setIconTint(unread ? null
                : ContextCompat.getColorStateList(getContext(), R.color.home_forest));
        binding.notifications.setContentDescription(getResources().getString(
                unread ? R.string.inbox_bell_unread : R.string.notifications));
    }
}
