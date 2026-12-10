package com.agentu.app.utils;

import java.util.Locale;

public final class AgentFilters {
    private AgentFilters() {
    }

    public static boolean containsQuery(String query, String... values) {
        String search = query.trim().toLowerCase(Locale.ROOT);
        for (String value : values) {
            if (value.toLowerCase(Locale.ROOT).contains(search)) {
                return true;
            }
        }
        return false;
    }

    public static boolean matchesCourse(String filter, String course) {
        return filter.isEmpty() || filter.equals(course);
    }
}
