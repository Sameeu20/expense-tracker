package com.expensetracker.core.budgets;

import java.time.LocalDate;

/** A budget month (from the user's month start day), both ends inclusive. */
public record PeriodRange(LocalDate start, LocalDate end) {
}
