package com.agentu.app.data.remote;

import android.util.Log;

import com.agentu.app.data.model.AssignmentDetails;
import com.agentu.app.data.model.AssignmentDetails.SolutionStatus;
import com.agentu.app.data.remote.BackendConfig.Route;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.concurrent.TimeUnit;

import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Response;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

public final class BackendClient {
    private final BackendConfig config;
    private final AgentApi api;

    public BackendClient(BackendConfig config) {
        this(config, new OkHttpClient.Builder()
                .followRedirects(false)
                .followSslRedirects(false)
                .retryOnConnectionFailure(false)
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(90, TimeUnit.SECONDS)
                .callTimeout(90, TimeUnit.SECONDS)
                .addInterceptor(chain -> {
                    okhttp3.Request request = chain.request();
                    Log.d("AgentUApi", "--> " + request.method() + " " + request.url());
                    try (okhttp3.Response response = chain.proceed(request)) {
                        okhttp3.ResponseBody body = response.body();
                        String bodyString = body != null ? body.string() : "";
                        Log.d("agentu.mudasarmajeed5.tech", "<-- " + response.code() + " " + request.url() + "\nBody: " + bodyString);
                        return response.newBuilder()
                                .body(okhttp3.ResponseBody.create(bodyString, body != null ? body.contentType() : null))
                                .build();
                    }
                })
                .build());
    }

    BackendClient(BackendConfig config, OkHttpClient client) {
        this.config = config;
        api = new Retrofit.Builder().baseUrl(config.baseUrl()).client(client)
                .addConverterFactory(GsonConverterFactory.create()).build().create(AgentApi.class);
    }

    public ApiDtos.SessionResponse exchange(String code) {
        return body(api.exchange(config.url(Route.AUTH_EXCHANGE), new ApiDtos.GoogleCodeRequest(code)));
    }

    public ApiDtos.SessionResponse session(String auth) {
        return body(api.session(config.url(Route.SESSION), auth));
    }

    public ApiDtos.DashboardResponse dashboard(String auth) {
        return body(api.dashboard(config.url(Route.DASHBOARD), auth));
    }

    java.util.List<ApiDtos.InboxEntry> notifications(String auth) {
        HttpUrl url = config.url(Route.NOTIFICATIONS);
        return body(api.notifications(url == null ? config.baseUrl().resolve("api/notifications") : url, auth));
    }

    ApiDtos.AutomaticNotesState automaticNotes(String auth, String courseId, Boolean enabled) {
        HttpUrl courses = config.url(Route.COURSES);
        if (courses == null) {
            courses = config.baseUrl().resolve("api/courses");
        }
        var url = courses.newBuilder().addPathSegment(courseId).addPathSegment("automatic-notes").build();
        return enabled == null ? body(api.automaticNotes(url, auth))
                : body(api.setAutomaticNotes(url, auth, new ApiDtos.AutomaticNotesUpdate(enabled)));
    }

    AssignmentDetails assignmentDetails(String auth, String id) {
        var details = body(api.assignmentDetails(assignmentUrl(id).build(), auth));
        if (!id.equals(details.id)) {
            throw RemoteMapper.malformed();
        }
        var attachments = new ArrayList<AssignmentDetails.Attachment>();
        if (details.attachments != null) {
            for (var file : details.attachments) {
                if (file != null) {
                    attachments.add(new AssignmentDetails.Attachment(file.title, file.contentType, file.url));
                }
            }
        }
        return new AssignmentDetails(details.instructions, details.attachmentText, details.classroomUrl,
                Collections.unmodifiableList(attachments));
    }

    SolutionStatus startSolution(String auth, String id) {
        return solutionStatus(body(api.startSolution(assignmentUrl(id).addPathSegment("solution").build(), auth)));
    }

    SolutionStatus solutionStatus(String auth, String id) {
        return solutionStatus(body(api.solutionStatus(assignmentUrl(id).addPathSegment("solution").build(), auth)));
    }

    byte[] solutionDocument(String auth, String id) {
        var url = assignmentUrl(id).addPathSegment("solution").addPathSegment("document").build();
        int limit = 8 * 1024 * 1024;
        try (ResponseBody response = body(api.solutionDocument(url, auth));
                var output = new ByteArrayOutputStream()) {
            if (response.contentType() == null
                    || !AssignmentDetails.SOLUTION_MIME.equalsIgnoreCase(
                            response.contentType().type() + "/" + response.contentType().subtype())
                    || response.contentLength() > limit) {
                throw RemoteMapper.malformed();
            }
            byte[] buffer = new byte[8192];
            var input = response.byteStream();
            for (int read; (read = input.read(buffer)) != -1;) {
                if (output.size() + read > limit) {
                    throw RemoteMapper.malformed();
                }
                output.write(buffer, 0, read);
            }
            byte[] bytes = output.toByteArray();
            if (bytes.length < 4 || bytes[0] != 'P' || bytes[1] != 'K' || bytes[2] != 3 || bytes[3] != 4) {
                throw RemoteMapper.malformed();
            }
            return bytes;
        } catch (IOException failure) {
            throw new BackendFailure("The solution document could not be downloaded", 0);
        }
    }

    private HttpUrl.Builder assignmentUrl(String id) {
        HttpUrl base = config.url(Route.ASSIGNMENTS);
        if (base == null) {
            base = config.baseUrl().resolve("api/assignments");
        }
        return base.newBuilder().addPathSegment(id);
    }

    private static SolutionStatus solutionStatus(ApiDtos.SolutionProgress progress) {
        if (progress.status == null) {
            throw RemoteMapper.malformed();
        }
        try {
            return SolutionStatus.valueOf(progress.status);
        } catch (IllegalArgumentException failure) {
            throw RemoteMapper.malformed();
        }
    }

    public void refreshClassroom(String auth) {
        var url = config.url(Route.REFRESH_CLASSROOM);
        if (url != null) {
            execute(api.refreshClassroom(url, auth));
        }
    }

    public void refreshJobs(String auth) {
        execute(api.refreshJobs(config.url(Route.REFRESH_JOBS), auth));
    }

    public ApiDtos.GenerationResponse generate(String auth, String materialId) {
        return body(api.generate(config.url(Route.GENERATE_NOTES), auth, new ApiDtos.GenerateNotesRequest(materialId)));
    }

    public ApiDtos.GenerationResponse generation(String auth, String operationId) {
        return body(api.generation(config.url(Route.GENERATION_STATUS), auth, operationId));
    }

    public ApiDtos.Note retryDrive(String auth, String noteId) {
        return body(api.retryDrive(config.url(Route.RETRY_DRIVE), auth, new ApiDtos.DriveRetryRequest(noteId)));
    }

    public void signOut(String auth) {
        execute(api.signOut(config.url(Route.SIGN_OUT), auth));
    }

    public void registerDevice(String auth, String token, boolean enabled) {
        var url = config.url(Route.REGISTER_DEVICE);
        if (url == null) {
            throw new BackendFailure("Device registration is unavailable", 404);
        }
        execute(api.registerDevice(url, auth,
                new ApiDtos.DeviceRegistrationRequest(token, enabled)));
    }

    private static <T> T body(Call<T> call) {
        T value = execute(call).body();
        if (value == null) {
            throw new BackendFailure("The backend returned an empty response", 0);
        }
        return value;
    }

    private static <T> Response<T> execute(Call<T> call) {
        Response<T> response;
        try {
            response = call.execute();
        } catch (IOException | IllegalStateException | com.google.gson.JsonParseException exception) {
            throw new BackendFailure("The backend request could not complete", 0);
        }
        if (!response.isSuccessful()) {
            if (response.errorBody() != null) {
                response.errorBody().close();
            }
            throw new BackendFailure("The backend returned HTTP " + response.code(), response.code());
        }
        return response;
    }
}
