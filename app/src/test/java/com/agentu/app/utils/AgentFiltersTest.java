package com.agentu.app.utils;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class AgentFiltersTest {
    @Test
    public void queryMatchesEitherFieldIgnoringCaseAndOuterSpaces() {
        assertTrue(AgentFilters.containsQuery("  NORTH  ", "Android Intern", "Northstar Labs"));
        assertTrue(AgentFilters.containsQuery("", "Android Intern"));
        assertFalse(AgentFilters.containsQuery("backend", "Android Intern", "TechNova"));
    }

    @Test
    public void courseFilterSupportsAllCoursesOrAnExactCourse() {
        assertTrue(AgentFilters.matchesCourse("", "Computer Networks"));
        assertTrue(AgentFilters.matchesCourse("Computer Networks", "Computer Networks"));
        assertFalse(AgentFilters.matchesCourse("Database Systems", "Computer Networks"));
    }
}
