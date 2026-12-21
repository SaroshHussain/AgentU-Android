package com.agentu.app.data.remote;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.agentu.app.data.model.DashboardSnapshot;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Protocol;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;
import okio.Buffer;

public class RemoteDashboardRepositoryTest {
    private static final String NOTE =
            "{\"id\":\"n\",\"title\":\"Stored note\",\"courseId\":\"c\",\"sourceFile\":\"lecture.pdf\","
            + "\"createdAt\":\"2026-12-11T09:00:00Z\",\"driveStatus\":\"SAVED\",\"content\":{"
            + "\"overview\":\"Overview\",\"concepts\":\"Concepts\",\"definitions\":\"Definitions\","
            + "\"example\":\"Example\",\"summary\":\"Summary\"}}";
    private static final String DASHBOARD = "{\"refreshedAt\":null,\"jobs\":[],"
            + "\"courses\":[{\"id\":\"c\",\"name\":\"Networks\"}],\"assignments\":["
            + "{\"id\":\"a\",\"courseId\":\"c\",\"title\":\"Routing worksheet\",\"submitted\":false}],"
            + "\"materials\":[{\"id\":\"m\",\"courseId\":\"c\",\"title\":\"Routing\",\"fileName\":\"lecture.pdf\","
            + "\"mimeType\":\"application/pdf\"}],\"notes\":[]}";

    @Test
    public void fetchesNotesReadyNotificationsForTheSignedInAccount() {
        OkHttpClient transport = new OkHttpClient.Builder().addInterceptor(chain -> {
            Request request = chain.request();
            assertEquals("GET", request.method());
            assertEquals("/api/notifications", request.url().encodedPath());
            assertEquals("Bearer test-session", request.header("Authorization"));
            return response(request, 200, "[{\"id\":\"notice\",\"type\":\"NOTES_READY\","
                    + "\"subjectId\":\"note\",\"message\":\"Your lecture notes are ready.\","
                    + "\"createdAt\":\"2026-12-19T09:00:00Z\",\"read\":false}]");
        }).build();

        var entries = repository(transport).notifications();

        assertEquals(1, entries.size());
        assertEquals("NOTES_READY", entries.get(0).type);
        assertEquals("note", entries.get(0).subjectId);
        assertFalse(entries.get(0).read);
    }

    @Test
    public void automaticNotesReadsAndSavesTheRuleForTheSelectedCourse() {
        List<String> requests = new ArrayList<>();
        OkHttpClient transport = new OkHttpClient.Builder().addInterceptor(chain -> {
            Request request = chain.request();
            assertEquals("Bearer test-session", request.header("Authorization"));
            requests.add(request.method() + " " + request.url().encodedPath());
            if ("PUT".equals(request.method())) {
                Buffer body = new Buffer();
                request.body().writeTo(body);
                assertEquals("{\"enabled\":true}", body.readUtf8());
                return response(request, 200, "{\"enabled\":true,\"googleConnected\":true,\"runs\":[]}");
            }
            return response(request, 200, "{\"enabled\":false,\"googleConnected\":true,\"runs\":[]}");
        }).build();
        var repository = repository(transport);

        assertFalse(repository.automaticNotes("course-1", null).enabled);
        assertTrue(repository.automaticNotes("course-1", true).enabled);
        assertEquals(List.of("GET /api/courses/course-1/automatic-notes",
                "PUT /api/courses/course-1/automatic-notes"), requests);
    }

    @Test
    public void configuredTransportMapsLiveDataAndKeepsLastSnapshotAfterAFailedRefresh() {
        List<String> requests = new ArrayList<>();
        OkHttpClient transport = new OkHttpClient.Builder().addInterceptor(chain -> {
            Request request = chain.request();
            requests.add(request.method() + " " + request.url().encodedPath());
            assertEquals("Bearer test-session", request.header("Authorization"));
            if (requests.size() == 1) {
                return response(request, 200, DASHBOARD);
            }
            if (requests.size() == 2) {
                Buffer body = new Buffer();
                request.body().writeTo(body);
                assertEquals("{\"materialId\":\"m\"}", body.readUtf8());
                return response(request, 200, "{\"status\":\"SUCCEEDED\",\"note\":" + NOTE + "}");
            }
            return response(request, 503, "{}");
        }).build();
        RemoteDashboardRepository repository = repository(transport);

        DashboardSnapshot first = repository.load();
        assertTrue(first.jobs.isEmpty());
        assertNull(first.assignments.get(0).dueAt);
        assertEquals(Arrays.asList("Networks"), repository.courses());
        assertTrue(repository.materials().get(0).isSupported());
        assertEquals("n", repository.generateNote("m"));
        assertEquals(DashboardSnapshot.Note.DriveState.SAVED, repository.load().notes.get(0).driveState);
        assertFalse(assertThrows(BackendFailure.class, repository::refresh).requiresSignIn());
        assertEquals("n", repository.load().notes.get(0).id);
        assertEquals(Arrays.asList("GET /api/dashboard", "POST /api/generate_notes", "GET /api/dashboard"), requests);
    }

    @Test
    public void jobWithoutEmploymentTypeDoesNotBreakTheDashboard() {
        String job = "{\"id\":\"job\",\"title\":\"Developer\",\"company\":\"Example\","
                + "\"type\":null,\"receivedAt\":\"2026-12-11T09:00:00Z\"}";
        String dashboard = DASHBOARD.replace("\"jobs\":[]", "\"jobs\":[" + job + "]");
        OkHttpClient transport = new OkHttpClient.Builder()
                .addInterceptor(chain -> response(chain.request(), 200, dashboard)).build();

        DashboardSnapshot snapshot = repository(transport).load();

        assertEquals("", snapshot.jobs.get(0).type);
        assertEquals("a", snapshot.assignments.get(0).id);
    }

    @Test
    public void dashboardExcludesBothCoursesAndTheirRelatedRecords() {
        String dashboard = "{\"jobs\":[],\"courses\":["
                + "{\"id\":\"fest\",\"name\":\"Quran Seerah Fest (fall 2025)\",\"active\":true},"
                + "{\"id\":\"quiz\",\"name\":\"Qur’anic Studies (Quiz) & Seerah (Quiz)\",\"active\":true},"
                + "{\"id\":\"c\",\"name\":\"Seerah\",\"active\":true}],"
                + "\"assignments\":[{\"id\":\"fest-work\",\"courseId\":\"fest\",\"title\":\"Past assignment\","
                + "\"submitted\":false,\"dueAt\":\"2025-12-01T00:00:00Z\"},"
                + "{\"id\":\"quiz-work\",\"courseId\":\"quiz\",\"title\":\"Past quiz\","
                + "\"submitted\":false,\"dueAt\":\"2025-12-02T00:00:00Z\"},"
                + "{\"id\":\"a\",\"courseId\":\"c\",\"title\":\"Worksheet\",\"submitted\":false}],"
                + "\"materials\":[{\"courseId\":\"fest\"},{\"courseId\":\"quiz\"},"
                + "{\"id\":\"m\",\"courseId\":\"c\",\"title\":\"Lecture\",\"fileName\":\"lecture.pdf\"}],"
                + "\"notes\":[{\"courseId\":\"fest\"},{\"courseId\":\"quiz\"}," + NOTE + "],"
                + "\"automationRuns\":[{\"courseId\":\"fest\",\"title\":\"Filtered\",\"status\":\"SAVED\"},"
                + "{\"courseId\":\"c\",\"title\":\"Lecture\",\"status\":\"SAVED\",\"noteId\":\"n\"}]}";
        OkHttpClient transport = new OkHttpClient.Builder()
                .addInterceptor(chain -> response(chain.request(), 200, dashboard)).build();
        RemoteDashboardRepository repository = repository(transport);

        DashboardSnapshot snapshot = repository.load();

        assertEquals(Map.of("c", "Seerah"), repository.courseFolders());
        assertEquals(Map.of("c", "Seerah"), repository.enrolledCourseFolders());
        assertEquals(List.of("Seerah"), repository.activeCourses());
        assertEquals(1, snapshot.assignments.size());
        assertEquals(1, snapshot.pendingCount());
        assertEquals("a", snapshot.assignments.get(0).id);
        assertEquals(1, repository.materials().size());
        assertEquals("m", repository.materials().get(0).id);
        assertEquals(1, snapshot.notes.size());
        assertEquals("n", snapshot.notes.get(0).id);
        assertEquals(1, snapshot.automationRuns.size());
        assertEquals("Seerah", snapshot.automationRuns.get(0).course);
        assertEquals("n", snapshot.automationRuns.get(0).noteId);
    }

    @Test
    public void notesFoldersRequireActiveEnrollmentButHistoricalNotesStayAvailable() {
        String dashboard = DASHBOARD.replace("\"id\":\"c\",\"name\":\"Networks\"",
                "\"id\":\"c\",\"name\":\"Networks\",\"active\":false},"
                        + "{\"id\":\"enrolled\",\"name\":\"Computer Architecture and Organization\",\"active\":true},"
                        + "{\"id\":\"unknown\",\"name\":\"Enrollment Unknown\"")
                .replace("\"notes\":[]", "\"notes\":[" + NOTE + "]");
        OkHttpClient transport = new OkHttpClient.Builder()
                .addInterceptor(chain -> response(chain.request(), 200, dashboard)).build();
        RemoteDashboardRepository repository = repository(transport);

        DashboardSnapshot snapshot = repository.load();

        assertEquals(Map.of("enrolled", "Computer Architecture and Organization"), repository.enrolledCourseFolders());
        assertEquals("Networks", repository.courseFolders().get("c"));
        assertEquals("n", snapshot.notes.get(0).id);
        assertEquals("Networks", snapshot.notes.get(0).course);
    }

    @Test
    public void dashboardOmitsTheLegacyChatGptAdviceListing() {
        String advice = "{\"id\":\"advice\",\"title\":\"Tailor your application to the job\","
                + "\"company\":\"ChatGPT\",\"receivedAt\":\"2026-12-11T03:31:00Z\"}";
        String hiring = advice.replace("advice", "hiring")
                .replace("Tailor your application to the job", "Software Engineer");
        String dashboard = DASHBOARD.replace("\"jobs\":[]", "\"jobs\":[" + advice + "," + hiring + "]");
        OkHttpClient transport = new OkHttpClient.Builder()
                .addInterceptor(chain -> response(chain.request(), 200, dashboard)).build();

        DashboardSnapshot snapshot = repository(transport).load();

        assertEquals(1, snapshot.jobs.size());
        assertEquals("hiring", snapshot.jobs.get(0).id);
    }

    @Test
    public void jobsRejectConversationRecordsAndInvalidListings() {
        String conversation = "{\"id\":\"chat\",\"title\":\"Developer\",\"company\":\"Example\","
                + "\"recordType\":\"AI_RESPONSE\",\"receivedAt\":\"2026-12-11T09:00:00Z\"}";
        String invalid = "{\"id\":\"invalid\",\"title\":\"Developer\",\"recordType\":\"JOB_LISTING\"}";
        String job = conversation.replace("AI_RESPONSE", "JOB_LISTING").replace("chat", "listing");
        String dashboard = DASHBOARD.replace("\"jobs\":[]", "\"jobs\":[" + conversation + "," + invalid + "," + job + "]");
        OkHttpClient transport = new OkHttpClient.Builder()
                .addInterceptor(chain -> response(chain.request(), 200, dashboard)).build();

        DashboardSnapshot snapshot = repository(transport).load();

        assertEquals(1, snapshot.jobs.size());
        assertEquals("listing", snapshot.jobs.get(0).id);
        assertEquals("a", snapshot.assignments.get(0).id);
    }

    @Test
    public void expiredSessionIsDistinguishableFromAnUnavailableBackend() {
        OkHttpClient transport = new OkHttpClient.Builder()
                .addInterceptor(chain -> response(chain.request(), 401, "{}")).build();
        assertTrue(assertThrows(BackendFailure.class, () -> repository(transport).load()).requiresSignIn());
    }

    @Test
    public void initialLoadUsesSavedClassroomDataAndOnlyExplicitRefreshStartsSync() {
        List<String> requests = new ArrayList<>();
        OkHttpClient transport = new OkHttpClient.Builder().addInterceptor(chain -> {
            Request request = chain.request();
            requests.add(request.method() + " " + request.url().encodedPath());
            if ("POST".equals(request.method())) {
                return response(request, 200, "{}");
            }
            return response(request, 200, DASHBOARD);
        }).build();
        BackendConfig config = BackendConfig.parse("https://agentu.test/api/",
                BackendConfigTest.routes(), "", "");
        RemoteDashboardRepository repository = new RemoteDashboardRepository(
                new BackendClient(config, transport), () -> "Bearer test-session", true);

        repository.load();
        assertEquals(Arrays.asList("GET /api/dashboard"), requests);

        repository.refresh();
        assertEquals(Arrays.asList("GET /api/dashboard", "POST /api/refresh_classroom",
                "GET /api/dashboard"), requests);
    }

    private static RemoteDashboardRepository repository(OkHttpClient transport) {
        BackendConfig config = BackendConfig.parse("https://agentu.test/api/", BackendConfigTest.routes(), "", "");
        return new RemoteDashboardRepository(new BackendClient(config, transport), () -> "Bearer test-session");
    }

    private static Response response(Request request, int status, String json) {
        return new Response.Builder().request(request).protocol(Protocol.HTTP_1_1).code(status)
                .message("Test response").body(ResponseBody.create(MediaType.get("application/json"), json)).build();
    }
}
