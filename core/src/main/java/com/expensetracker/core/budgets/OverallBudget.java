package com.expensetracker.core.budgets;

import java.time.LocalDate;
import java.util.Currency;

/** A user's overall monthly budget and the budget month that contains a given day. */
public record OverallBudget(long amountMinor, Currency currency, LocalDate periodStart, LocalDate periodEnd) {
}
