package com.agentu.app.data.model;

import java.time.Duration;
import java.time.Instant;

public enum DeadlineStatus {
    ALL, OVERDUE, DUE_SOON, PENDING, SUBMITTED;

    private static final Duration SOON_WINDOW = Duration.ofDays(3);

    public static DeadlineStatus forAssignment(DashboardSnapshot.Assignment assignment, Instant now) {
        if (assignment.submitted) {
            return SUBMITTED;
        }
        if (assignment.dueAt == null) {
            return PENDING;
        }
        if (assignment.dueAt.isBefore(now)) {
            return OVERDUE;
        }
        return Duration.between(now, assignment.dueAt).compareTo(SOON_WINDOW) <= 0 ? DUE_SOON : PENDING;
    }
}
