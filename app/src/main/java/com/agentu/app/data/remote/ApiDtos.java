package com.agentu.app.data.remote;

import com.google.gson.annotations.SerializedName;

import java.util.List;

/** Wire models for the proposed contract, kept separate from Room and UI models. */
public final class ApiDtos {
    private ApiDtos() {
    }

    public static final class GoogleCodeRequest {
        @SerializedName("serverAuthCode") public final String serverAuthCode;

        public GoogleCodeRequest(String serverAuthCode) {
            this.serverAuthCode = serverAuthCode;
        }
    }

    public static final class SessionResponse {
        @SerializedName("accessToken") public String accessToken;
        @SerializedName("expiresAt") public String expiresAt;
        @SerializedName("userId") public String userId;
        @SerializedName("grantedScopes") public List<String> grantedScopes;
        @SerializedName("displayName") public String displayName;
        @SerializedName("email") public String email;
        @SerializedName("photoUrl") public String photoUrl;
    }

    public static final class DashboardResponse {
        @SerializedName("refreshedAt") public String refreshedAt;
        @SerializedName("jobs") public List<Job> jobs;
        @SerializedName("courses") public List<Course> courses;
        @SerializedName("assignments") public List<Assignment> assignments;
        @SerializedName("materials") public List<Material> materials;
        @SerializedName("notes") public List<Note> notes;
        @SerializedName("automationRuns") public List<AutomaticNotesRun> automationRuns;
    }

    public static final class Job {
        @SerializedName("id") public String id;
        @SerializedName("title") public String title;
        @SerializedName("company") public String company;
        @SerializedName("location") public String location;
        @SerializedName("type") public String type;
        @SerializedName("receivedAt") public String receivedAt;
        @SerializedName("summary") public String summary;
        @SerializedName("skills") public String skills;
        @SerializedName("originalEmail") public String originalEmail;
        @SerializedName("applyUrl") public String applyUrl;
        @SerializedName("recordType") public String recordType;
    }

    public static final class Course {
        @SerializedName("id") public String id;
        @SerializedName("name") public String name;
        @SerializedName("active") public Boolean active;
    }

    public static final class InboxEntry {
        @SerializedName("id") public String id;
        @SerializedName("type") public String type;
        @SerializedName("subjectId") public String subjectId;
        @SerializedName("message") public String message;
        @SerializedName("createdAt") public String createdAt;
        @SerializedName("read") public boolean read;
    }

    static final class AutomaticNotesUpdate {
        @SerializedName("enabled") final boolean enabled;

        AutomaticNotesUpdate(boolean enabled) {
            this.enabled = enabled;
        }
    }

    public static final class AutomaticNotesState {
        @SerializedName("enabled") public boolean enabled;
        @SerializedName("googleConnected") public boolean googleConnected;
        @SerializedName("runs") public List<AutomaticNotesRun> runs;
    }

    public static final class AutomaticNotesRun {
        @SerializedName("courseId") public String courseId;
        @SerializedName("title") public String title;
        @SerializedName("status") public String status;
        @SerializedName("noteId") public String noteId;
    }

    public static final class Assignment {
        @SerializedName("id") public String id;
        @SerializedName("title") public String title;
        @SerializedName("courseId") public String courseId;
        @SerializedName("dueAt") public String dueAt;
        @SerializedName("submitted") public Boolean submitted;
    }

    public static final class AssignmentDetails {
        @SerializedName("id") public String id;
        @SerializedName("instructions") public String instructions;
        @SerializedName("attachmentText") public String attachmentText;
        @SerializedName("classroomUrl") public String classroomUrl;
        @SerializedName("attachments") public List<AssignmentAttachment> attachments;
    }

    public static final class AssignmentAttachment {
        @SerializedName("title") public String title;
        @SerializedName("contentType") public String contentType;
        @SerializedName("url") public String url;
    }

    public static final class SolutionProgress {
        @SerializedName("status") public String status;
    }

    public static final class Material {
        @SerializedName("lectureKey") public String lectureKey;
        @SerializedName("id") public String id;
        @SerializedName("courseId") public String courseId;
        @SerializedName("fileName") public String fileName;
        @SerializedName("mimeType") public String mimeType;
        @SerializedName("title") public String title;
    }

    public static final class Note {
        @SerializedName("materialId") public String materialId;
        @SerializedName("id") public String id;
        @SerializedName("title") public String title;
        @SerializedName("courseId") public String courseId;
        @SerializedName("sourceFile") public String sourceFile;
        @SerializedName("createdAt") public String createdAt;
        @SerializedName("content") public NoteSections content;
        @SerializedName("driveStatus") public String driveStatus;
        @SerializedName("driveUrl") public String driveUrl;
    }

    public static final class NoteSections {
        @SerializedName("overview") public String overview;
        @SerializedName("concepts") public String concepts;
        @SerializedName("definitions") public String definitions;
        @SerializedName("example") public String example;
        @SerializedName("summary") public String summary;
    }

    public static final class GenerateNotesRequest {
        @SerializedName("materialId") public final String materialId;

        public GenerateNotesRequest(String materialId) {
            this.materialId = materialId;
        }
    }

    public static final class GenerationResponse {
        @SerializedName("operationId") public String operationId;
        @SerializedName("status") public String status;
        @SerializedName("note") public Note note;
    }

    public static final class DriveRetryRequest {
        @SerializedName("noteId") public final String noteId;

        public DriveRetryRequest(String noteId) {
            this.noteId = noteId;
        }
    }

    public static final class DeviceRegistrationRequest {
        @SerializedName("token") public final String token;
        @SerializedName("platform") public final String platform;
        @SerializedName("enabled") public final boolean enabled;

        public DeviceRegistrationRequest(String token, boolean enabled) {
            this.token = token;
            this.platform = "ANDROID";
            this.enabled = enabled;
        }
    }
}
