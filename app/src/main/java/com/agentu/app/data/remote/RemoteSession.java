package com.agentu.app.data.remote;

import java.time.Instant;

/** Process-scoped session. Google credentials and backend bearer tokens are kept off disk. */
public final class RemoteSession {
    private static volatile RemoteSession active;
    private final BackendClient client;
    private final String bearer;
    private final String userId;
    private final Instant expiresAt;
    private final RemoteDashboardRepository repository;
    private volatile boolean closed;

    private RemoteSession(BackendClient client, ApiDtos.SessionResponse response) {
        this.client = client;
        String token = RemoteMapper.required(response.accessToken);
        if (token.chars().anyMatch(character -> character < 33 || character > 126)) {
            throw RemoteMapper.malformed();
        }
        bearer = "Bearer " + token;
        userId = RemoteMapper.required(response.userId);
        expiresAt = RemoteMapper.instant(response.expiresAt);
        repository = new RemoteDashboardRepository(client, this::authorization);
    }

    public static RemoteSession start(BackendConfig config, String code) {
        BackendClient client = new BackendClient(config);
        RemoteSession session = new RemoteSession(client, client.exchange(code));
        try {
            session.repository.load();
            return session;
        } catch (RuntimeException failure) {
            // The exchange succeeded but initial data could not be loaded.
            session.invalidate();
            throw failure;
        }
    }

    public static RemoteSession active() {
        return active;
    }

    public static void activate(RemoteSession session) {
        active = session;
    }

    public static RemoteSession detach() {
        RemoteSession previous = active;
        active = null;
        if (previous != null) {
            previous.closed = true;
        }
        return previous;
    }

    public RemoteDashboardRepository repository() {
        return repository;
    }

    public boolean matchesUser(String id) {
        return !closed && expiresAt.isAfter(Instant.now()) && userId.equals(id);
    }

    public void registerDevice(String token, boolean enabled) {
        client.registerDevice(authorization(), token, enabled);
    }

    public void invalidate() {
        closed = true;
        try {
            client.signOut(bearer);
        } catch (BackendFailure failure) {
            // Local sign-out is complete even if the server is unreachable.
            android.util.Log.w("AgentU", "Backend session revocation could not be confirmed");
        }
    }

    private String authorization() {
        if (closed || !expiresAt.isAfter(Instant.now())) {
            throw new BackendFailure("The backend session has expired", 401);
        }
        return bearer;
    }
}
