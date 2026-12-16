package com.agentu.app.data.remote;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.Locale;
import java.util.stream.Collectors;

public class BackendConfigTest {
    @Test
    public void emptyOrUnsafeDeploymentConfigCannotEnableTheLiveSource() {
        assertNull(BackendConfig.parse("", "", "", ""));
        assertNull(parse("http://agentu.test/api/", routes()));
        assertNull(parse("https://agentu.test/api", routes()));
        assertNull(parse("https://user@agentu.test/api/", routes()));
        assertNull(parse("https://agentu.test/api/?q=1", routes()));
        assertNull(parse("https://agentu.test/api/", "DASHBOARD=dashboard"));
        assertNull(parse("https://agentu.test/api/", routes().replace("dashboard", "../dashboard")));
        assertNull(parse("https://agentu.test/api/", routes().replace("dashboard", "https://other.test/dashboard")));
        assertNull(parse("https://agentu.test/api/", routes() + ";DASHBOARD=other"));
    }

    @Test
    public void completeExplicitRoutesResolveWithinTheApprovedBasePath() {
        BackendConfig config = parse("https://agentu.test/api/", routes());
        assertNotNull(config);
        assertEquals("https://agentu.test/api/dashboard", config.url(BackendConfig.Route.DASHBOARD).toString());
        assertFalse(config.googleReady());
        assertTrue(BackendConfig.parse("https://agentu.test/api/", routes(),
                "public-test-client.apps.googleusercontent.com", "openid profile").googleReady());
    }

    @Test
    public void savedDemoCannotOverrideConfiguredGoogleSignIn() {
        BackendConfig live = BackendConfig.parse("https://agentu.test/", routes(),
                "public-test-client.apps.googleusercontent.com", "openid profile");
        assertFalse(BackendConfig.allowsDemo(true, live));
        assertFalse(BackendConfig.allowsDemo(false, null));
        assertTrue(BackendConfig.allowsDemo(true, null));
        assertTrue(BackendConfig.allowsDemo(true, parse("https://agentu.test/", routes())));
    }

    static String routes() {
        return Arrays.stream(BackendConfig.Route.values())
                .map(route -> route.name() + "=" + route.name().toLowerCase(Locale.ROOT))
                .collect(Collectors.joining(";"));
    }

    private BackendConfig parse(String url, String routes) {
        return BackendConfig.parse(url, routes, "", "");
    }
}
