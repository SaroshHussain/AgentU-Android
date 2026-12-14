package com.agentu.app.utils;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleOwner;

import com.agentu.app.R;
import com.agentu.app.data.remote.RemoteSession;

import java.io.IOException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

/** Applies the same account photo and fallback initials on every main tab. */
public final class ProfileAvatar {
    private static final OkHttpClient CLIENT = new OkHttpClient.Builder()
            .callTimeout(8, TimeUnit.SECONDS)
            .followRedirects(false)
            .build();

    private ProfileAvatar() {}

    public static void bind(FrameLayout container, TextView initialsView, ImageView photoView,
            String fallbackInitials, LifecycleOwner owner) {
        RemoteSession session = RemoteSession.active();
        String displayName = session == null ? null : session.displayName();
        String label = displayName == null || displayName.trim().isEmpty() ? fallbackInitials : displayName.trim();
        initialsView.setText(label.substring(0, label.offsetByCodePoints(0, 1)).toUpperCase());
        container.setOnClickListener(view -> {
            if (view.getContext() instanceof com.agentu.app.MainActivity) {
                ((com.agentu.app.MainActivity) view.getContext()).openProfile();
            }
        });
        if (session == null || session.photoUrl() == null) return;
        CompletableFuture.supplyAsync(() -> load(session.photoUrl())).thenAccept(bitmap -> {
            if (bitmap == null) return;
            new Handler(Looper.getMainLooper()).post(() -> {
                if (owner.getLifecycle().getCurrentState() != Lifecycle.State.DESTROYED
                        && RemoteSession.active() == session) {
                    photoView.setImageBitmap(bitmap);
                    photoView.setVisibility(View.VISIBLE);
                    initialsView.setVisibility(View.GONE);
                }
            });
        });
    }

    private static Bitmap load(String rawUrl) {
        HttpUrl url = HttpUrl.parse(rawUrl);
        if (url == null || !url.isHttps() || !url.host().endsWith(".googleusercontent.com")
                || !url.username().isEmpty() || !url.password().isEmpty()) return null;
        try (Response response = CLIENT.newCall(new Request.Builder().url(url).build()).execute()) {
            if (!response.isSuccessful() || response.body() == null) return null;
            byte[] bytes = response.peekBody(512 * 1024 + 1L).bytes();
            return bytes.length > 512 * 1024 ? null : BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
        } catch (IOException ignored) {
            return null;
        }
    }
}
