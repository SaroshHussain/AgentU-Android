package com.agentu.app.data.remote;

import com.agentu.app.data.remote.BackendConfig.Route;

import java.io.IOException;
import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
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
