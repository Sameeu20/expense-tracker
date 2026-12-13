package com.expensetracker.core.categories;

import java.util.UUID;

/** What other modules may know about a category. */
public record CategoryRef(UUID id, UUID parentId, String name, CategoryKind kind, String colour, boolean archived) {
}
