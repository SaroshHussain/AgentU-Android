package com.agentu.app.data.remote;

import com.agentu.app.BuildConfig;

import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import okhttp3.HttpUrl;

public final class BackendConfig {
    public static final String SUBMISSIONS_SCOPE = "https://www.googleapis.com/auth/classroom.student-submissions.me.readonly";
    private static final String COURSEWORK_SCOPE = "https://www.googleapis.com/auth/classroom.coursework.me.readonly";
    public enum Route {
        AUTH_EXCHANGE, SESSION, SIGN_OUT, DASHBOARD, JOBS, REFRESH_JOBS, COURSES, ASSIGNMENTS, MATERIALS, NOTES,
        GENERATE_NOTES, GENERATION_STATUS, RETRY_DRIVE, REGISTER_DEVICE, REFRESH_CLASSROOM, NOTIFICATIONS
    }

    private final HttpUrl baseUrl;
    private final Map<Route, String> routes;
    private final String googleClientId;
    private final List<String> googleScopes;

    private BackendConfig(HttpUrl baseUrl, Map<Route, String> routes, String googleClientId, List<String> scopes) {
        this.baseUrl = baseUrl;
        this.routes = routes;
        this.googleClientId = googleClientId;
        this.googleScopes = Collections.unmodifiableList(scopes);
    }

    public static BackendConfig configured() {
        return parse(BuildConfig.BACKEND_URL, BuildConfig.BACKEND_ROUTES,
                BuildConfig.GOOGLE_SERVER_CLIENT_ID, BuildConfig.GOOGLE_SCOPES);
    }

    static BackendConfig parse(String url, String routeMap, String clientId, String scopes) {
        HttpUrl base = HttpUrl.parse(url.trim());
        if (base == null || !base.isHttps() || !base.encodedPath().endsWith("/")
                || !base.encodedUsername().isEmpty() || !base.encodedPassword().isEmpty()
                || base.query() != null || base.fragment() != null) {
            return null;
        }
        Map<Route, String> routes = new EnumMap<>(Route.class);
        for (String entry : routeMap.split(";")) {
            String[] parts = entry.trim().split("=", 2);
            if (parts.length != 2 || !parts[1].matches("[A-Za-z0-9_-]+(?:/[A-Za-z0-9_-]+)*")) {
                return null;
            }
            try {
                if (routes.put(Route.valueOf(parts[0].toUpperCase(Locale.ROOT)), parts[1]) != null) {
                    return null;
                }
            } catch (IllegalArgumentException exception) {
                return null;
            }
        }
        var requiredRoutes = EnumSet.of(Route.AUTH_EXCHANGE, Route.SIGN_OUT, Route.DASHBOARD, Route.REFRESH_JOBS,
                Route.GENERATE_NOTES, Route.GENERATION_STATUS, Route.RETRY_DRIVE);
        if (!routes.keySet().containsAll(requiredRoutes)) {
            return null;
        }
        return new BackendConfig(base, routes, clientId.trim(), Arrays.asList(scopes.trim().split("\\s+")));
    }

    public static boolean hasCourseAccess(List<String> scopes) {
        return scopes.contains("https://www.googleapis.com/auth/classroom.courses.readonly");
    }

    public static boolean hasClassroomAccess(List<String> scopes) {
        return hasCourseAccess(scopes) && hasCourseworkScope(scopes);
    }

    public static boolean hasCourseworkScope(List<String> scopes) {
        return scopes.contains(COURSEWORK_SCOPE) || scopes.contains(SUBMISSIONS_SCOPE);
    }

    public static boolean isCourseworkScope(String scope) {
        return COURSEWORK_SCOPE.equals(scope) || SUBMISSIONS_SCOPE.equals(scope);
    }

    public static boolean allowsDemo(boolean debug, BackendConfig config) {
        return debug && (config == null || !config.googleReady());
    }

    public boolean googleReady() {
        return googleClientId.matches("[A-Za-z0-9-]+\\.apps\\.googleusercontent\\.com")
                && googleScopes.contains("openid");
    }

    public String googleClientId() {
        return googleClientId;
    }

    public List<String> googleScopes() {
        return googleScopes;
    }

    HttpUrl baseUrl() {
        return baseUrl;
    }

    HttpUrl url(Route route) {
        String path = routes.get(route);
        return path == null ? null : baseUrl.resolve(path);
    }
}
