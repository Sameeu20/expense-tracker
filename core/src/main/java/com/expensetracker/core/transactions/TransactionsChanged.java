package com.expensetracker.core.transactions;

import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;

/**
 * Published inside the transaction that added, changed, deleted or restored a user's transactions.
 * {@code dates} holds every day whose totals may have changed (old and new dates on an edit).
 */
public record TransactionsChanged(UUID userId, Set<LocalDate> dates) {
}
