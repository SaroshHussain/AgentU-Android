package com.agentu.app.data.repository;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.agentu.app.data.model.DashboardSnapshot;

import org.junit.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;

public class MockDashboardRepositoryTest {
    private final Instant now = Instant.parse("2026-12-11T09:00:00Z");
    private final DashboardRepository repository = new MockDashboardRepository(Clock.fixed(now, ZoneOffset.UTC));

    @Test
    public void dashboardSelectsLatestItemsAndNearestUnsubmittedFutureDeadline() {
        DashboardSnapshot data = repository.load();

        assertEquals(3, data.pendingCount());
        assertEquals("MAD semester project proposal", data.nextAssignment(now).get().title);
        assertEquals("Normalize the enrollment schema", data.nextAssignment(now.plus(2, ChronoUnit.DAYS)).get().title);
        assertFalse(data.nextAssignment(now.plus(5, ChronoUnit.DAYS)).isPresent());
        assertEquals("Android Developer Intern", data.recentJob().get().title);
        assertEquals("Android Activity Lifecycle", data.recentNote().get().title);
    }

    @Test
    public void refreshRecordsLocalTimeAndPreservesFixtureDeadlines() {
        DashboardSnapshot initial = repository.load();
        DashboardSnapshot refreshed = repository.refresh();

        assertNull(initial.refreshedAt);
        assertEquals(now, refreshed.refreshedAt);
        assertEquals(initial.nextAssignment(now).get().dueAt, refreshed.nextAssignment(now).get().dueAt);
        assertTrue(refreshed.jobs.equals(initial.jobs) && refreshed.notes.equals(initial.notes));
    }
}
