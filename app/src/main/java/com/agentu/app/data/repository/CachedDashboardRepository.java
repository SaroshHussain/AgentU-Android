package com.agentu.app.data.repository;

import com.agentu.app.data.local.AgentDatabase;
import com.agentu.app.data.local.AssignmentEntity;
import com.agentu.app.data.local.CacheDao;
import com.agentu.app.data.local.CacheMetadata;
import com.agentu.app.data.local.JobEntity;
import com.agentu.app.data.local.NoteEntity;
import com.agentu.app.data.model.DashboardSnapshot;
import com.agentu.app.data.model.DashboardSnapshot.Note;
import com.agentu.app.data.model.LectureMaterial;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.stream.Collectors;

/** SQLite is the source of truth. The demo catalog supplies the initial records and lecture files. */
public final class CachedDashboardRepository implements DashboardRepository {
    private final AgentDatabase database;
    private final CacheDao cache;
    private final Clock clock;

    public CachedDashboardRepository(AgentDatabase database, Clock clock) {
        this.database = database;
        this.cache = database.cache();
        this.clock = clock;
    }

    @Override
    public DashboardSnapshot load() {
        return database.runInTransaction(() -> {
            seedIfNeeded();
            return snapshot();
        });
    }

    @Override
    public DashboardSnapshot refresh() {
        return database.runInTransaction(() -> {
            seedIfNeeded();
            cache.markRefreshed(clock.millis());
            return snapshot();
        });
    }

    private void seedIfNeeded() {
        if (cache.metadata() != null) {
            return;
        }
        DashboardSnapshot demo = new MockDashboardRepository(clock).load();
        cache.insertJobs(demo.jobs.stream().map(JobEntity::from).collect(Collectors.toList()));
        cache.insertAssignments(demo.assignments.stream().map(AssignmentEntity::from).collect(Collectors.toList()));
        cache.insertNotes(demo.notes.stream().map(NoteEntity::from).collect(Collectors.toList()));
        cache.insertMetadata(new CacheMetadata());
    }

    private DashboardSnapshot snapshot() {
        Long refreshedAt = cache.metadata().refreshedAt;
        return new DashboardSnapshot(
                cache.jobs().stream().map(JobEntity::toModel).collect(Collectors.toList()),
                cache.assignments().stream().map(AssignmentEntity::toModel).collect(Collectors.toList()),
                cache.notes().stream().map(NoteEntity::toModel).collect(Collectors.toList()),
                refreshedAt == null ? null : Instant.ofEpochMilli(refreshedAt));
    }

    @Override
    public List<String> courses() {
        return DemoCatalog.COURSES;
    }

    @Override
    public List<LectureMaterial> materials() {
        return DemoCatalog.MATERIALS;
    }

    @Override
    public String generateNote(String materialId) {
        Note note = DemoCatalog.createNote(materialId, clock.instant());
        if (note == null) {
            return null;
        }
        database.runInTransaction(() -> {
            seedIfNeeded();
            cache.insertNote(NoteEntity.from(note));
        });
        return note.id;
    }

    @Override
    public boolean retryDriveSave(String noteId) {
        return cache.retryDriveSave(noteId) > 0;
    }
}
