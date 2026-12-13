package com.expensetracker.core.categories;

import java.util.UUID;

/**
 * Published synchronously inside the merge transaction; listeners move their own references from
 * {@code sourceId} to {@code targetId}.
 */
public record CategoriesMerged(UUID userId, UUID sourceId, UUID targetId) {
}
