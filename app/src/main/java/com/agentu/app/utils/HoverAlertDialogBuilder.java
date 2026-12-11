package com.agentu.app.utils;

import android.content.Context;
import android.view.Window;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

/** Installs the same mouse feedback in AgentU dialogs, which own a separate window. */
public final class HoverAlertDialogBuilder extends MaterialAlertDialogBuilder {
    public HoverAlertDialogBuilder(Context context) {
        super(context);
    }

    @NonNull
    @Override
    public AlertDialog create() {
        AlertDialog dialog = super.create();
        Window window = dialog.getWindow();
        if (window != null) {
            MouseHoverFeedback.install(window);
        }
        return dialog;
    }
}
