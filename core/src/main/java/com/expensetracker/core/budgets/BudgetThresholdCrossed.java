package com.expensetracker.core.budgets;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Published when spending first reaches one of a budget's alert thresholds in a period.
 * {@code categoryId} is {@code null} for the overall budget.
 */
public record BudgetThresholdCrossed(UUID userId, UUID budgetId, UUID categoryId, LocalDate periodStart,
        int threshold, int percentUsed) {
}
