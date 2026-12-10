package com.agentu.app.data.remote;

import com.agentu.app.BuildConfig;

import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import okhttp3.HttpUrl;

public final class BackendConfig {
    public enum Route {
        AUTH_EXCHANGE, SESSION, SIGN_OUT, DASHBOARD, JOBS, REFRESH_JOBS, COURSES, ASSIGNMENTS, MATERIALS, NOTES,
        GENERATE_NOTES, GENERATION_STATUS, RETRY_DRIVE, REGISTER_DEVICE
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
        if (!routes.keySet().containsAll(Arrays.asList(Route.values()))) {
            return null;
        }
        return new BackendConfig(base, routes, clientId.trim(), Arrays.asList(scopes.trim().split("\\s+")));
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
        return baseUrl.resolve(routes.get(route));
    }
}
