package com.agentu.app.data.remote;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import com.agentu.app.data.model.AssignmentDetails;
import com.agentu.app.data.model.AssignmentDetails.SolutionStatus;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Protocol;
import okhttp3.Response;
import okhttp3.ResponseBody;

public class AssignmentTransportTest {

    private static final String AUTHORIZATION = "Bearer test-session";

    @Test
    public void retrievesIndividualAttachmentsAndDownloadsOnlyTheSelectedAssignmentSolution() {
        List<String> requests = new ArrayList<>();
        byte[] document = {'P', 'K', 3, 4, 5};
        OkHttpClient transport = new OkHttpClient.Builder().addInterceptor(chain -> {
            var request = chain.request();
            assertEquals(AUTHORIZATION, request.header("Authorization"));
            requests.add(request.method() + " " + request.url().encodedPath());
            ResponseBody body;
            if (requests.size() == 1) {
                body = json("{\"id\":\"a\",\"instructions\":\"Solve routing worksheet.\","
                        + "\"attachments\":[{\"title\":\"worksheet.pdf\",\"contentType\":\"application/pdf\","
                        + "\"url\":\"https://drive.google.com/open?id=abc\"}]}");
            } else if (requests.size() == 2) {
                body = json("{\"status\":\"QUEUED\"}");
            } else if (requests.size() == 3) {
                body = json("{\"status\":\"DONE\"}");
            } else {
                body = ResponseBody.create(MediaType.get(AssignmentDetails.SOLUTION_MIME), document);
            }
            return new Response.Builder().request(request).protocol(Protocol.HTTP_1_1)
                    .code(200).message("OK").body(body).build();
        }).build();
        BackendClient backend = client(transport);

        var details = backend.assignmentDetails(AUTHORIZATION, "a");
        assertEquals("Solve routing worksheet.", details.instructions);
        assertEquals(1, details.attachments.size());
        assertEquals("worksheet.pdf", details.attachments.get(0).title);
        assertEquals("https://drive.google.com/open?id=abc", details.attachments.get(0).url);
        assertEquals(SolutionStatus.QUEUED, backend.startSolution(AUTHORIZATION, "a"));
        assertEquals(SolutionStatus.DONE, backend.solutionStatus(AUTHORIZATION, "a"));
        assertArrayEquals(document, backend.solutionDocument(AUTHORIZATION, "a"));
        assertEquals(Arrays.asList("GET /api/assignments/a", "POST /api/assignments/a/solution",
                "GET /api/assignments/a/solution", "GET /api/assignments/a/solution/document"), requests);
    }

    @Test
    public void rejectsAnUnexpectedResponseInPlaceOfTheWordDocument() {
        OkHttpClient transport = new OkHttpClient.Builder().addInterceptor(chain ->
                new Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                        .code(200).message("OK").body(json("{\"error\":\"not a document\"}")).build()).build();

        assertThrows(BackendFailure.class, () -> client(transport).solutionDocument(AUTHORIZATION, "a"));
    }

    @Test
    public void olderRouteConfigurationUsesDefaultAssignmentPath() {
        OkHttpClient transport = new OkHttpClient.Builder().addInterceptor(chain -> {
            assertEquals("/api/assignments/a", chain.request().url().encodedPath());
            return new Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                    .code(200).message("OK").body(json("{\"id\":\"a\",\"attachments\":[]}")).build();
        }).build();
        String routes = BackendConfigTest.routes().replace(";ASSIGNMENTS=assignments", "");
        BackendClient backend = new BackendClient(BackendConfig.parse("https://agentu.test/", routes, "", ""), transport);

        assertEquals(0, backend.assignmentDetails(AUTHORIZATION, "a").attachments.size());
    }

    private static BackendClient client(OkHttpClient transport) {
        return new BackendClient(BackendConfig.parse("https://agentu.test/api/",
                BackendConfigTest.routes(), "", ""), transport);
    }

    private static ResponseBody json(String value) {
        return ResponseBody.create(MediaType.get("application/json"), value);
    }
}
