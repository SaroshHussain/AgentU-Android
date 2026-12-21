package com.agentu.app.data.remote;

import com.agentu.app.data.model.DashboardSnapshot;
import com.agentu.app.data.model.DashboardSnapshot.Note;
import com.agentu.app.data.model.LectureMaterial;
import com.agentu.app.data.repository.DashboardRepository;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/** Holds only the active account's last successful snapshot. Demo records stay in their own Room database. */
public final class RemoteDashboardRepository implements DashboardRepository {
    private final BackendClient client;
    private final Supplier<String> authorization;
    private final boolean classroomAuthorized;
    private volatile Map<String, String> courseIndex = Collections.emptyMap();
    private volatile Map<String, String> enrolledCourses = Collections.emptyMap();
    private volatile List<LectureMaterial> materials = Collections.emptyList();
    private volatile List<String> courses = Collections.emptyList();
    private volatile List<String> activeCourses = Collections.emptyList();
    private DashboardSnapshot snapshot;

    RemoteDashboardRepository(BackendClient client, Supplier<String> authorization) {
        this(client, authorization, false);
    }

    RemoteDashboardRepository(BackendClient client, Supplier<String> authorization, boolean classroomAuthorized) {
        this.client = client;
        this.authorization = authorization;
        this.classroomAuthorized = classroomAuthorized;
    }

    @Override
    public DashboardSnapshot load() {
        return snapshot == null ? fetchSnapshot() : snapshot;
    }

    @Override
    public DashboardSnapshot refresh() {
        if (classroomAuthorized) {
            client.refreshClassroom(authorization.get());
        }
        return fetchSnapshot();
    }

    @Override
    public DashboardSnapshot reloadSnapshot() {
        return fetchSnapshot();
    }

    private DashboardSnapshot fetchSnapshot() {
        ApiDtos.DashboardResponse wire = client.dashboard(authorization.get());
        RemoteMapper.excludeClassroomCourses(wire);
        Map<String, String> mappedCourses = RemoteMapper.courses(wire.courses);
        DashboardSnapshot updated = RemoteMapper.dashboard(wire, mappedCourses);
        List<LectureMaterial> updatedMaterials = RemoteMapper.materials(wire.materials, mappedCourses);

        enrolledCourses = RemoteMapper.enrolledCourses(wire.courses);
        courseIndex = mappedCourses;
        courses = Collections.unmodifiableList(new ArrayList<>(mappedCourses.values()));
        var enrolled = new ArrayList<String>();
        for (ApiDtos.Course course : wire.courses) {
            if (!Boolean.FALSE.equals(course.active)) {
                enrolled.add(mappedCourses.get(course.id));
            }
        }
        activeCourses = Collections.unmodifiableList(enrolled);
        materials = Collections.unmodifiableList(updatedMaterials);
        return snapshot = updated;
    }

    @Override
    public DashboardSnapshot refreshJobs() {
        client.refreshJobs(authorization.get());
        return fetchSnapshot();
    }

    @Override
    public Map<String, String> courseFolders() {
        return courseIndex;
    }

    @Override
    public Map<String, String> enrolledCourseFolders() {
        return enrolledCourses;
    }

    @Override
    public List<String> courses() {
        return courses;
    }

    @Override
    public List<String> activeCourses() {
        return activeCourses;
    }

    @Override
    public List<LectureMaterial> materials() {
        return materials;
    }

    public ApiDtos.AutomaticNotesState automaticNotes(String courseId, Boolean enabled) {
        return client.automaticNotes(authorization.get(), courseId, enabled);
    }

    public List<ApiDtos.InboxEntry> notifications() {
        return client.notifications(authorization.get());
    }

    @Override
    public String generateNote(String materialId) {
        ApiDtos.GenerationResponse result = client.generate(authorization.get(), materialId);
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(180);
        while (pending(result) && System.nanoTime() < deadline) {
            String operationId = RemoteMapper.required(result.operationId);
            try {
                TimeUnit.SECONDS.sleep(2);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                return null;
            }
            result = client.generation(authorization.get(), operationId);
        }
        if (!"SUCCEEDED".equals(result.status)) {
            return null;
        }
        Note note = RemoteMapper.note(result.note, courseIndex);
        updateNote(note);
        return note.id;
    }

    @Override
    public boolean retryDriveSave(String noteId) {
        Note note = RemoteMapper.note(client.retryDrive(authorization.get(), noteId), courseIndex);
        if (!noteId.equals(note.id)) {
            throw RemoteMapper.malformed();
        }
        updateNote(note);
        return note.driveState == Note.DriveState.SAVED;
    }

    private boolean pending(ApiDtos.GenerationResponse response) {
        return "QUEUED".equals(response.status) || "RUNNING".equals(response.status);
    }

    private void updateNote(Note note) {
        List<Note> notes = new ArrayList<>(snapshot.notes);
        notes.removeIf(existing -> note.id.equals(existing.id));
        notes.add(note);
        snapshot = new DashboardSnapshot(snapshot.jobs, snapshot.assignments, notes, snapshot.refreshedAt,
                snapshot.automationRuns);
    }
}
