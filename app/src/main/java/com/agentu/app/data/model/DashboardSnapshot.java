package com.agentu.app.data.model;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

public final class DashboardSnapshot {
    public static final class Job {
        public final String id;
        public final String summary;
        public final String skills;
        public final String email;
        public final String applyUrl;
        public final String title;
        public final String company;
        public final String location;
        public final String type;
        public final Instant receivedAt;

        public Job(String id, String title, String company, String location, String type, Instant receivedAt,
                String summary, String skills, String email, String applyUrl) {
            this.id = id;
            this.summary = summary;
            this.skills = skills;
            this.email = email;
            this.applyUrl = applyUrl;
            this.title = title;
            this.company = company;
            this.location = location;
            this.type = type;
            this.receivedAt = receivedAt;
        }
    }

    public static final class Assignment {
        public final String id;
        public final String title;
        public final String course;
        public final Instant dueAt;
        public final boolean submitted;

        public Assignment(String id, String title, String course, Instant dueAt, boolean submitted) {
            this.id = id;
            this.title = title;
            this.course = course;
            this.dueAt = dueAt;
            this.submitted = submitted;
        }
    }

    public static final class Note {
        public enum DriveState { LOCAL, FAILED, DEMO_SAVED, SAVED, LEGACY_TEXT }

        public final String id;
        public final NoteContent content;
        public final DriveState driveState;
        public final String driveUrl;
        public final String title;
        public final String course;
        public final String sourceFile;
        public final String courseId;
        public final String materialId;
        public final Instant createdAt;

        public Note(String id, String title, String course, String sourceFile, Instant createdAt,
                NoteContent content, DriveState driveState, String driveUrl) {
            this(id, title, course, course, null, sourceFile, createdAt, content, driveState, driveUrl);
        }

        public Note(String id, String title, String courseId, String course, String materialId, String sourceFile,
                Instant createdAt, NoteContent content, DriveState driveState, String driveUrl) {
            this.courseId = courseId;
            this.materialId = materialId;
            this.id = id;
            this.content = content;
            this.driveState = driveState;
            this.driveUrl = driveUrl;
            this.title = title;
            this.course = course;
            this.sourceFile = sourceFile;
            this.createdAt = createdAt;
        }
    }

    public final List<Job> jobs;
    public final List<Assignment> assignments;
    public final List<Note> notes;
    public final List<AutomationRun> automationRuns;
    public final Instant refreshedAt;

    public DashboardSnapshot(List<Job> jobs, List<Assignment> assignments, List<Note> notes,
            Instant refreshedAt) {
        this(jobs, assignments, notes, refreshedAt, Collections.emptyList());
    }

    public DashboardSnapshot(List<Job> jobs, List<Assignment> assignments, List<Note> notes,
            Instant refreshedAt, List<AutomationRun> automationRuns) {
        this.jobs = Collections.unmodifiableList(new ArrayList<>(jobs));
        this.assignments = Collections.unmodifiableList(new ArrayList<>(assignments));
        this.notes = Collections.unmodifiableList(new ArrayList<>(notes));
        this.refreshedAt = refreshedAt;
        this.automationRuns = Collections.unmodifiableList(new ArrayList<>(automationRuns));
    }

    public static final class AutomationRun {
        public final String courseId;
        public final String course;
        public final String title;
        public final String status;
        public final String noteId;

        public AutomationRun(String courseId, String course, String title, String status, String noteId) {
            this.courseId = courseId;
            this.course = course;
            this.title = title;
            this.status = status;
            this.noteId = noteId;
        }
    }

    public long pendingCount() {
        return assignments.stream().filter(item -> !item.submitted).count();
    }

    public Optional<Assignment> nextAssignment(Instant now) {
        return assignments.stream()
                .filter(item -> !item.submitted && item.dueAt != null && !item.dueAt.isBefore(now))
                .min(Comparator.comparing(item -> item.dueAt));
    }

    public Optional<Job> recentJob() {
        return jobs.stream().max(Comparator.comparing(item -> item.receivedAt));
    }

    public Optional<Note> recentNote() {
        return notes.stream().max(Comparator.comparing(item -> item.createdAt));
    }
}
