package com.agentu.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import androidx.room.Room;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.agentu.app.data.local.AgentDatabase;
import com.agentu.app.data.model.DashboardSnapshot;
import com.agentu.app.data.model.DashboardSnapshot.Note;
import com.agentu.app.data.repository.CachedDashboardRepository;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

@RunWith(AndroidJUnit4.class)
public class CachePersistenceTest {
    @Test
    public void reopeningSQLiteRetainsDemoRowsGeneratedNotesRefreshAndDriveState() {
        Context context = ApplicationProvider.getApplicationContext();
        String name = "cache-test-" + UUID.randomUUID() + ".db";
        Instant now = Instant.parse("2026-12-11T09:00:00Z");
        Clock clock = Clock.fixed(now, ZoneOffset.UTC);
        String generatedId;
        Instant firstDeadline;
        try {
            AgentDatabase database = open(context, name);
            try {
                CachedDashboardRepository repo = new CachedDashboardRepository(database, clock);
                firstDeadline = repo.load().nextAssignment(now).get().dueAt;
                generatedId = repo.generateNote("uml");
                assertNotNull(generatedId);
                assertTrue(repo.retryDriveSave("database-sample"));
                assertEquals(now, repo.refresh().refreshedAt);
            } finally {
                database.close();
            }
            database = open(context, name);
            try {
                Clock later = Clock.fixed(now.plusSeconds(3600), ZoneOffset.UTC);
                CachedDashboardRepository repo = new CachedDashboardRepository(database, later);
                DashboardSnapshot restored = repo.load();
                assertEquals(3, restored.jobs.size());
                assertEquals(4, restored.assignments.size());
                assertEquals(4, restored.notes.size());
                assertEquals(firstDeadline, restored.nextAssignment(now).get().dueAt);
                assertEquals(now, restored.refreshedAt);
                Note note = restored.recentNote().get();
                assertEquals(generatedId, note.id);
                assertEquals("UML Sequence Diagrams", note.title);
                assertTrue(note.content.concepts.contains("lifelines"));
                assertFalse(repo.retryDriveSave("database-sample"));
                assertEquals(Note.DriveState.DEMO_SAVED, restored.notes.stream()
                        .filter(item -> item.id.equals("database-sample")).findFirst().get().driveState);
            } finally {
                database.close();
            }
        } finally {
            context.deleteDatabase(name);
        }
    }

    private AgentDatabase open(Context context, String name) {
        return Room.databaseBuilder(context, AgentDatabase.class, name).build();
    }
}
