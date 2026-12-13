package com.expensetracker.core.budgets;

import java.util.UUID;

/** Published inside the transaction that created a budget; {@code categoryId} is null for the overall budget. */
public record BudgetCreated(UUID userId, UUID budgetId, UUID categoryId) {
}
