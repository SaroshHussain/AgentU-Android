package com.agentu.app.data.remote;

import java.util.List;

import okhttp3.HttpUrl;
import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.Header;
import retrofit2.http.POST;
import retrofit2.http.PUT;
import retrofit2.http.Query;
import retrofit2.http.Streaming;
import retrofit2.http.Url;

interface AgentApi {
    @POST Call<ApiDtos.SessionResponse> exchange(@Url HttpUrl url, @Body ApiDtos.GoogleCodeRequest body);

    @GET Call<ApiDtos.SessionResponse> session(@Url HttpUrl url, @Header("Authorization") String auth);

    @POST Call<Void> signOut(@Url HttpUrl url, @Header("Authorization") String auth);

    @GET Call<ApiDtos.DashboardResponse> dashboard(@Url HttpUrl url, @Header("Authorization") String auth);

    @GET Call<List<ApiDtos.InboxEntry>> notifications(@Url HttpUrl url, @Header("Authorization") String auth);

    @GET Call<List<ApiDtos.Job>> jobs(@Url HttpUrl url, @Header("Authorization") String auth);

    @POST Call<Void> refreshClassroom(@Url HttpUrl url, @Header("Authorization") String auth);

    @POST Call<Void> refreshJobs(@Url HttpUrl url, @Header("Authorization") String auth);

    @GET Call<List<ApiDtos.Course>> courses(@Url HttpUrl url, @Header("Authorization") String auth);

    @GET Call<ApiDtos.AutomaticNotesState> automaticNotes(@Url HttpUrl url, @Header("Authorization") String auth);

    @PUT Call<ApiDtos.AutomaticNotesState> setAutomaticNotes(@Url HttpUrl url, @Header("Authorization") String auth,
            @Body ApiDtos.AutomaticNotesUpdate body);

    @GET Call<List<ApiDtos.Assignment>> assignments(@Url HttpUrl url, @Header("Authorization") String auth);

    @GET Call<ApiDtos.AssignmentDetails> assignmentDetails(@Url HttpUrl url, @Header("Authorization") String auth);

    @POST Call<ApiDtos.SolutionProgress> startSolution(@Url HttpUrl url, @Header("Authorization") String auth);

    @GET Call<ApiDtos.SolutionProgress> solutionStatus(@Url HttpUrl url, @Header("Authorization") String auth);

    @Streaming
    @GET Call<ResponseBody> solutionDocument(@Url HttpUrl url, @Header("Authorization") String auth);

    @GET Call<List<ApiDtos.Material>> materials(@Url HttpUrl url, @Header("Authorization") String auth);

    @GET Call<List<ApiDtos.Note>> notes(@Url HttpUrl url, @Header("Authorization") String auth);

    @POST Call<ApiDtos.GenerationResponse> generate(@Url HttpUrl url, @Header("Authorization") String auth,
            @Body ApiDtos.GenerateNotesRequest body);

    @GET Call<ApiDtos.GenerationResponse> generation(@Url HttpUrl url, @Header("Authorization") String auth,
            @Query("operationId") String operationId);

    @POST Call<ApiDtos.Note> retryDrive(@Url HttpUrl url, @Header("Authorization") String auth,
            @Body ApiDtos.DriveRetryRequest body);

    @POST Call<Void> registerDevice(@Url HttpUrl url, @Header("Authorization") String auth,
            @Body ApiDtos.DeviceRegistrationRequest body);
}
