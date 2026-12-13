package com.agentu.app.data.model;

import java.util.List;

public final class AssignmentDetails {
    public static final String SOLUTION_MIME =
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document";

    public final String instructions;
    public final String attachmentText;
    public final String classroomUrl;
    public final List<Attachment> attachments;

    public AssignmentDetails(String instructions, String attachmentText, String classroomUrl,
            List<Attachment> attachments) {
        this.instructions = instructions;
        this.attachmentText = attachmentText;
        this.classroomUrl = classroomUrl;
        this.attachments = attachments;
    }

    public static final class Attachment {
        public final String title;
        public final String contentType;
        public final String url;

        public Attachment(String title, String contentType, String url) {
            this.title = title;
            this.contentType = contentType;
            this.url = url;
        }
    }

    public enum SolutionStatus {
        QUEUED, RUNNING, DONE, FAILED
    }
}
