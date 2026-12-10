package com.agentu.app.data.model;

import static org.junit.Assert.assertEquals;

import com.agentu.app.data.model.DashboardSnapshot.Assignment;

import org.junit.Test;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

public class DeadlineStatusTest {
    private final Instant now = Instant.parse("2026-12-11T09:00:00Z");

    @Test
    public void deadlineWindowIncludesTheCurrentInstantAndExactlyThreeDays() {
        assertEquals(DeadlineStatus.OVERDUE, status(now.minusSeconds(1), false));
        assertEquals(DeadlineStatus.DUE_SOON, status(now, false));
        Instant windowEnd = now.plus(3, ChronoUnit.DAYS);
        assertEquals(DeadlineStatus.DUE_SOON, status(windowEnd, false));
        assertEquals(DeadlineStatus.PENDING, status(windowEnd.plusSeconds(1), false));
    }

    @Test
    public void submittedTakesPriorityAndMissingDateStaysPending() {
        assertEquals(DeadlineStatus.SUBMITTED, status(now.minusSeconds(1), true));
        assertEquals(DeadlineStatus.PENDING, status(null, false));
    }

    private DeadlineStatus status(Instant due, boolean submitted) {
        return DeadlineStatus.forAssignment(new Assignment("test", "Lab report", "Networks", due, submitted), now);
    }
}
