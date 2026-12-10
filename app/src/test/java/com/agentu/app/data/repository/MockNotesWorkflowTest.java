package com.agentu.app.data.repository;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.agentu.app.data.model.DashboardSnapshot.Note;
import com.agentu.app.data.model.DashboardSnapshot.Note.DriveState;

import org.junit.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

public class MockNotesWorkflowTest {
    private final Instant now = Instant.parse("2026-12-11T09:00:00Z");
    private final DashboardRepository repository = new MockDashboardRepository(Clock.fixed(now, ZoneOffset.UTC));

    @Test
    public void notesGenerationUsesTheSelectedLectureAndUpdatesTheDashboard() {
        int original = repository.load().notes.size();
        String id = repository.generateNote("uml");

        assertNotNull(id);
        assertEquals(original + 1, repository.load().notes.size());
        Note note = repository.load().recentNote().get();
        assertEquals(id, note.id);
        assertEquals("UML Sequence Diagrams", note.title);
        assertEquals(DriveState.LOCAL, note.driveState);
    }

    @Test
    public void unsupportedOrUnreadableLectureDoesNotCreateNotes() {
        int original = repository.load().notes.size();
        assertNull(repository.generateNote("archive"));
        assertNull(repository.generateNote("locked"));
        assertNull(repository.generateNote("unknown"));
        assertEquals(original, repository.load().notes.size());
    }

    @Test
    public void retryUpdatesOnlyTheFailedNote() {
        assertTrue(repository.retryDriveSave("database-sample"));
        Note saved = repository.load().notes.stream()
                .filter(note -> note.id.equals("database-sample")).findFirst().get();
        assertEquals(DriveState.DEMO_SAVED, saved.driveState);
        assertFalse(repository.retryDriveSave("database-sample"));
        assertFalse(repository.retryDriveSave("greedy-sample"));
    }
}
