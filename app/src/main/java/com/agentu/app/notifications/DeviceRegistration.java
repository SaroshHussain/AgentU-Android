package com.agentu.app.notifications;

import android.content.Context;
import android.util.Log;

import com.agentu.app.data.local.UserPreferences;
import com.agentu.app.data.remote.BackendFailure;
import com.agentu.app.data.remote.RemoteSession;
import com.google.firebase.FirebaseApp;
import com.google.firebase.messaging.FirebaseMessaging;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class DeviceRegistration {
    private static final ExecutorService IO = Executors.newSingleThreadExecutor();
    private static volatile String currentToken;
    private static volatile RemoteSession registeredSession;

    private DeviceRegistration() {
    }

    public static void sync(Context context) {
        Context app = context.getApplicationContext();
        RemoteSession session = RemoteSession.active();
        if (session == null || FirebaseApp.getApps(app).stream()
                .noneMatch(firebase -> FirebaseApp.DEFAULT_APP_NAME.equals(firebase.getName()))) {
            return;
        }
        if (!allowed(app)) {
            if (registeredSession == session && currentToken != null) {
                send(app, session, currentToken, false);
            }
            return;
        }
        FirebaseMessaging.getInstance().getToken()
                .addOnSuccessListener(token -> send(app, session, token, true))
                .addOnFailureListener(failure -> Log.w("AgentU", "Firebase token was unavailable"));
    }

    public static void onTokenChanged(Context context, String token) {
        RemoteSession session = RemoteSession.active();
        if (session != null && allowed(context)) {
            send(context.getApplicationContext(), session, token, true);
        }
    }

    private static boolean allowed(Context context) {
        return new UserPreferences(context).remindersEnabled() && ReminderNotifications.hasPermission(context);
    }

    private static void send(Context context, RemoteSession session, String token, boolean enable) {
        if (token == null || token.trim().isEmpty()) {
            return;
        }
        IO.execute(() -> {
            if (RemoteSession.active() != session || allowed(context) != enable) {
                return;
            }
            try {
                session.registerDevice(token, enable);
                currentToken = enable ? token : null;
                registeredSession = enable ? session : null;
                if (enable && RemoteSession.active() == session && !allowed(context)) {
                    session.registerDevice(token, false);
                    currentToken = null;
                    registeredSession = null;
                }
            } catch (BackendFailure failure) {
                Log.w("AgentU", "Backend reminder registration could not be updated");
            }
        });
    }
}
