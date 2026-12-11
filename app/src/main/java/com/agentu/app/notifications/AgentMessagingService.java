package com.agentu.app.notifications;

import androidx.annotation.NonNull;

import com.agentu.app.data.local.UserPreferences;
import com.agentu.app.data.remote.RemoteSession;
import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;

public final class AgentMessagingService extends FirebaseMessagingService {
    @Override
    public void onNewToken(@NonNull String token) {
        DeviceRegistration.onTokenChanged(this, token);
    }

    @Override
    public void onMessageReceived(@NonNull RemoteMessage message) {
        RemoteSession session = RemoteSession.active();
        if (session != null
                && session.matchesUser(message.getData().get("userId"))
                && "assignment_reminder".equals(message.getData().get("type"))
                && new UserPreferences(this).remindersEnabled()) {
            new NotificationInbox(this, session).recordReminder(message.getMessageId(), message.getSentTime());
            ReminderNotifications.showAssignmentReminder(this, message.getMessageId());
        }
    }
}
