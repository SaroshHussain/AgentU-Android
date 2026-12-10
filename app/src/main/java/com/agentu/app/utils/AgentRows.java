package com.agentu.app.utils;

import android.view.View;

import androidx.annotation.DrawableRes;
import androidx.annotation.StringRes;

import com.agentu.app.databinding.RowAgentBinding;

public final class AgentRows {
    private AgentRows() {
    }

    public static void bind(RowAgentBinding row, @DrawableRes int icon, @StringRes int title,
            @StringRes int description, View.OnClickListener action) {
        row.icon.setImageResource(icon);
        row.title.setText(title);
        row.subtitle.setText(description);
        row.chevron.setVisibility(action == null ? View.GONE : View.VISIBLE);
        row.getRoot().setOnClickListener(action);
        row.getRoot().setClickable(action != null);
        row.getRoot().setFocusable(action != null);
    }
}
