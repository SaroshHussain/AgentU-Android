package com.agentu.app.data.remote;

import com.agentu.app.data.model.DashboardSnapshot;
import com.agentu.app.data.model.DashboardSnapshot.Assignment;
import com.agentu.app.data.model.DashboardSnapshot.Job;
import com.agentu.app.data.model.DashboardSnapshot.Note;
import com.agentu.app.data.model.LectureMaterial;
import com.agentu.app.data.model.NoteContent;

import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

final class RemoteMapper {
    private RemoteMapper() {
    }

    static void excludeClassroomCourses(ApiDtos.DashboardResponse wire) {
        Set<String> excludedIds = requiredList(wire.courses).stream()
                .filter(course -> {
                    String name = required(course.name).trim().replace('’', '\'');
                    return "Quran Seerah Fest (Fall 2025)".equalsIgnoreCase(name)
                            || "Qur'anic Studies (Quiz) & Seerah (Quiz)".equalsIgnoreCase(name);
                })
                .map(course -> required(course.id))
                .collect(Collectors.toSet());
        if (excludedIds.isEmpty()) {
            return;
        }
        wire.courses = wire.courses.stream().filter(course -> !excludedIds.contains(course.id))
                .collect(Collectors.toList());
        wire.assignments = requiredList(wire.assignments).stream()
                .filter(item -> !excludedIds.contains(item.courseId)).collect(Collectors.toList());
        wire.materials = requiredList(wire.materials).stream()
                .filter(item -> !excludedIds.contains(item.courseId)).collect(Collectors.toList());
        wire.notes = requiredList(wire.notes).stream()
                .filter(item -> !excludedIds.contains(item.courseId)).collect(Collectors.toList());
    }

    static Map<String, String> courses(List<ApiDtos.Course> courses) {
        Map<String, String> result = new LinkedHashMap<>();
        for (ApiDtos.Course course : requiredList(courses)) {
            if (result.put(required(course.id), required(course.name)) != null) {
                throw malformed();
            }
        }
        return Collections.unmodifiableMap(result);
    }

    static Map<String, String> enrolledCourses(List<ApiDtos.Course> courses) {
        Map<String, String> result = new LinkedHashMap<>();
        for (ApiDtos.Course course : requiredList(courses)) {
            if (Boolean.TRUE.equals(course.active)) {
                result.put(required(course.id), required(course.name));
            }
        }
        return Collections.unmodifiableMap(result);
    }

    static DashboardSnapshot dashboard(ApiDtos.DashboardResponse wire, Map<String, String> courses) {
        return new DashboardSnapshot(
                jobs(wire.jobs),
                requiredList(wire.assignments).stream().map(item -> assignment(item, courses)).collect(Collectors.toList()),
                requiredList(wire.notes).stream().map(item -> note(item, courses)).collect(Collectors.toList()),
                instantOrNull(wire.refreshedAt),
                wire.automationRuns == null ? Collections.emptyList() : wire.automationRuns.stream()
                        .filter(Objects::nonNull)
                        .filter(run -> courses.containsKey(run.courseId) && run.title != null && run.status != null)
                        .map(run -> new DashboardSnapshot.AutomationRun(run.courseId, courses.get(run.courseId),
                                run.title, run.status, run.noteId))
                        .collect(Collectors.toList()));
    }

    static List<LectureMaterial> materials(List<ApiDtos.Material> wire, Map<String, String> courses) {
        return requiredList(wire).stream().map(item -> {
            String type;
            switch (optional(item.mimeType)) {
                case "application/pdf": type = "PDF"; break;
                case "application/vnd.openxmlformats-officedocument.presentationml.presentation": type = "PPTX"; break;
                case "application/vnd.openxmlformats-officedocument.wordprocessingml.document": type = "DOCX"; break;
                case "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet": type = "XLSX"; break;
                case "text/plain":
                case "text/markdown":
                case "text/csv": type = "Text"; break;
                default: type = "Other";
            }
            String title = required(item.title);
            String lecture = optional(item.lectureKey).isEmpty() ? title : item.lectureKey;
            return new LectureMaterial(required(item.id), item.courseId, course(courses, item.courseId), lecture,
                    required(item.fileName), type, title, null);
        }).collect(Collectors.toList());
    }

    private static List<Job> jobs(List<ApiDtos.Job> jobs) {
        if (jobs == null) {
            throw malformed();
        }
        return jobs.stream().filter(Objects::nonNull)
                // Older dashboard servers omit the marker but still return a dedicated Jobs collection.
                .filter(item -> item.recordType == null || "JOB_LISTING".equals(item.recordType))
                // Older servers stored this ChatGPT advice email as a listing.
                .filter(item -> !("ChatGPT".equalsIgnoreCase(optional(item.company))
                        && "Tailor your application to the job".equalsIgnoreCase(optional(item.title))))
                .map(RemoteMapper::jobOrNull).filter(Objects::nonNull).collect(Collectors.toList());
    }

    private static Job jobOrNull(ApiDtos.Job item) {
        try {
            return new Job(required(item.id), required(item.title), required(item.company), optional(item.location),
                    optional(item.type), instant(item.receivedAt), optional(item.summary), optional(item.skills),
                    optional(item.originalEmail), item.applyUrl);
        } catch (BackendFailure invalidRecord) {
            return null;
        }
    }

    private static Assignment assignment(ApiDtos.Assignment item, Map<String, String> courses) {
        if (item.submitted == null) {
            throw malformed();
        }
        return new Assignment(required(item.id), required(item.title), course(courses, item.courseId),
                instantOrNull(item.dueAt), item.submitted);
    }

    static Note note(ApiDtos.Note item, Map<String, String> courses) {
        if (item == null || item.content == null) {
            throw malformed();
        }
        Note.DriveState status;
        switch (required(item.driveStatus)) {
            case "SAVED": status = Note.DriveState.SAVED; break;
            case "LEGACY_TEXT": status = Note.DriveState.LEGACY_TEXT; break;
            case "FAILED": status = Note.DriveState.FAILED; break;
            case "LOCAL": status = Note.DriveState.LOCAL; break;
            default: throw malformed();
        }
        ApiDtos.NoteSections sections = item.content;
        return new Note(required(item.id), required(item.title), item.courseId, course(courses, item.courseId),
                item.materialId, required(item.sourceFile), instant(item.createdAt),
                new NoteContent(required(sections.overview), required(sections.concepts), required(sections.definitions),
                        required(sections.example), required(sections.summary)), status, item.driveUrl);
    }

    private static String course(Map<String, String> courses, String id) {
        return required(courses.get(id));
    }

    private static <T> List<T> requiredList(List<T> values) {
        if (values == null || values.stream().anyMatch(Objects::isNull)) {
            throw malformed();
        }
        return values;
    }

    static String required(String value) {
        if (value == null || value.trim().isEmpty()) {
            throw malformed();
        }
        return value;
    }

    private static String optional(String value) {
        return value == null ? "" : value;
    }

    private static Instant instantOrNull(String value) {
        return value == null ? null : instant(value);
    }

    static Instant instant(String value) {
        try {
            return Instant.parse(required(value));
        } catch (DateTimeParseException exception) {
            throw malformed();
        }
    }

    static BackendFailure malformed() {
        return new BackendFailure("The backend data does not match the contract", 0);
    }
}
