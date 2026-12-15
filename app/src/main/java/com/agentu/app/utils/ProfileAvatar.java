package com.agentu.app.utils;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleOwner;

import com.agentu.app.data.remote.RemoteSession;

import java.io.IOException;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

/** Binds the account photo and its initials fallback in the header and profile. */
public final class ProfileAvatar {
    private static final int MAX_IMAGE_BYTES = 512 * 1024;
    private static final int MAX_IMAGE_EDGE = 256;
    private static final OkHttpClient CLIENT = new OkHttpClient.Builder()
            .callTimeout(8, TimeUnit.SECONDS)
            .followRedirects(false)
            .build();

    private ProfileAvatar() {}

    public static void bind(TextView initialsView, ImageView photoView, String fallback, LifecycleOwner owner) {
        RemoteSession session = RemoteSession.active();
        String initials = session == null ? fallback : initials(session.displayName(), session.email(), fallback);
        initialsView.setText(initials);
        if (session == null || session.photoUrl() == null || session.photoUrl().isEmpty()) {
            return;
        }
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

    private static String initials(String name, String email, String fallback) {
        String label = name == null || name.trim().isEmpty() ? email : name;
        if (label == null || label.trim().isEmpty()) {
            label = fallback;
        }
        String[] words = label.trim().split("\\s+");
        String first = firstCharacter(words[0]);
        String last = words.length > 1 ? firstCharacter(words[words.length - 1]) : "";
        return (first + last).toUpperCase(Locale.getDefault());
    }

    private static String firstCharacter(String word) {
        return word.substring(0, word.offsetByCodePoints(0, 1));
    }

    private static Bitmap load(String rawUrl) {
        HttpUrl url = HttpUrl.parse(rawUrl);
        if (url == null || !url.isHttps() || !url.host().endsWith(".googleusercontent.com")
                || !url.username().isEmpty() || !url.password().isEmpty()) return null;
        try (Response response = CLIENT.newCall(new Request.Builder().url(url).build()).execute()) {
            if (!response.isSuccessful() || response.body() == null) return null;
            byte[] bytes = response.peekBody(MAX_IMAGE_BYTES + 1L).bytes();
            return bytes.length > MAX_IMAGE_BYTES ? null : decode(bytes);
        } catch (IOException ignored) {
            return null;
        }
    }

    private static Bitmap decode(byte[] bytes) {
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(bytes, 0, bytes.length, options);
        int edge = Math.max(options.outWidth, options.outHeight);
        if (options.outWidth <= 0 || options.outHeight <= 0) {
            return null;
        }
        options.inSampleSize = 1;
        while (edge / options.inSampleSize > MAX_IMAGE_EDGE) {
            options.inSampleSize *= 2;
        }
        options.inJustDecodeBounds = false;
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.length, options);
    }
}
