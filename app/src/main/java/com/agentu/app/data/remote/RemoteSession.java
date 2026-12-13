package com.agentu.app.data.remote;

import android.content.Context;

import com.agentu.app.data.model.AssignmentDetails;
import com.agentu.app.data.model.AssignmentDetails.SolutionStatus;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.UUID;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Process-scoped session. Google credentials and backend bearer tokens are kept off disk. */
public final class RemoteSession {
    private static volatile RemoteSession active;
    private final BackendClient client;
    private final String bearer;
    private final String userId;
    private final Instant expiresAt;
    private final List<String> grantedScopes;
    private final String displayName;
    private final String email;
    private final String photoUrl;
    private final RemoteDashboardRepository repository;
    private volatile boolean closed;

    private RemoteSession(BackendClient client, ApiDtos.SessionResponse response,
            List<String> grantedScopes, String displayName, String email) {
        this.client = client;
        List<String> scopes = response.grantedScopes == null ? grantedScopes : response.grantedScopes;
        this.grantedScopes = Collections.unmodifiableList(new ArrayList<>(scopes));
        this.displayName = response.displayName == null ? displayName : response.displayName;
        this.email = response.email == null ? email : response.email;
        photoUrl = response.photoUrl;
        String token = RemoteMapper.required(response.accessToken);
        if (token.chars().anyMatch(character -> character < 33 || character > 126)) {
            throw RemoteMapper.malformed();
        }
        bearer = "Bearer " + token;
        userId = RemoteMapper.required(response.userId);
        expiresAt = RemoteMapper.instant(response.expiresAt);
        repository = new RemoteDashboardRepository(client, this::authorization, BackendConfig.hasCourseAccess(scopes));
    }

    public static RemoteSession exchange(BackendConfig config, String code) {
        return exchange(config, code, Collections.emptyList(), null, null);
    }

    public static RemoteSession exchange(BackendConfig config, String code, List<String> scopes,
            String displayName, String email) {
        BackendClient client = new BackendClient(config);
        return new RemoteSession(client, client.exchange(code), scopes, displayName, email);
    }

    public static RemoteSession restore(BackendConfig config, String token) {
        if (config == null || config.url(BackendConfig.Route.SESSION) == null) {
            throw new BackendFailure("Session restoration is not configured", 0);
        }
        BackendClient client = new BackendClient(config);
        ApiDtos.SessionResponse response = client.session("Bearer " + token);
        if (!token.equals(response.accessToken)) {
            throw RemoteMapper.malformed();
        }
        return new RemoteSession(client, response, Collections.emptyList(), null, null);
    }

    public static RemoteSession start(BackendConfig config, String code) {
        RemoteSession session = exchange(config, code);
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

    public List<String> grantedScopes() {
        return !closed && expiresAt.isAfter(Instant.now()) ? grantedScopes : Collections.emptyList();
    }

    public String displayName() {
        return displayName;
    }

    public String email() {
        return email;
    }

    public String photoUrl() {
        return photoUrl;
    }

    public AssignmentDetails assignmentDetails(String id) {
        return client.assignmentDetails(authorization(), id);
    }

    public SolutionStatus startAssignmentSolution(String id) {
        return client.startSolution(authorization(), id);
    }

    public SolutionStatus assignmentSolutionStatus(String id) {
        return client.solutionStatus(authorization(), id);
    }

    public byte[] assignmentSolutionDocument(String id) {
        return client.solutionDocument(authorization(), id);
    }

    public RemoteDashboardRepository repository() {
        return repository;
    }

    public boolean sameAccount(RemoteSession other) {
        return userId.equals(other.userId);
    }

    public String notificationStorageKey() {
        return UUID.nameUUIDFromBytes(userId.getBytes(StandardCharsets.UTF_8)).toString();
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

    public void persist(Context context) {
        if (closed || !expiresAt.isAfter(Instant.now())) {
            throw new BackendFailure("The backend session has expired", 401);
        }
        RemoteSessionStorage.save(context, bearer.substring("Bearer ".length()));
    }

    private String authorization() {
        if (closed || !expiresAt.isAfter(Instant.now())) {
            throw new BackendFailure("The backend session has expired", 401);
        }
        return bearer;
    }
}
