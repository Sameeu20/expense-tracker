package com.expensetracker.core.support;

import java.util.Comparator;
import java.util.List;
import java.util.Map;

public final class TestData {

    private TestData() {
    }

    /** The active category with this name, or an archived one when no active one exists. */
    public static Map<String, Object> byName(List<Map<String, Object>> categories, String name) {
        return categories.stream()
                .filter(c -> name.equals(c.get("name")))
                .min(Comparator.comparing(c -> Boolean.TRUE.equals(c.get("archived"))))
                .orElseThrow(() -> new AssertionError("No category named " + name));
    }
}
