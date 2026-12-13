package com.expensetracker.core.budgets;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/** A budget month that starts on the user's month start day (1 to 28), both ends inclusive. */
record BudgetPeriod(LocalDate start, LocalDate end) {

    static BudgetPeriod containing(LocalDate date, int monthStartDay) {
        int day = Math.clamp(monthStartDay, 1, 28);
        LocalDate start = date.getDayOfMonth() >= day ? date.withDayOfMonth(day) : date.minusMonths(1).withDayOfMonth(day);
        return new BudgetPeriod(start, start.plusMonths(1).minusDays(1));
    }

    boolean contains(LocalDate date) {
        return !date.isBefore(start) && !date.isAfter(end);
    }

    int days() {
        return (int) ChronoUnit.DAYS.between(start, end) + 1;
    }

    /** Days from {@code today} to the end, today included; all of them for a future period, none for a past one. */
    int daysLeft(LocalDate today) {
        if (today.isBefore(start)) {
            return days();
        }
        if (today.isAfter(end)) {
            return 0;
        }
        return (int) ChronoUnit.DAYS.between(today, end) + 1;
    }

    BudgetPeriod previous() {
        return containing(start.minusDays(1), start.getDayOfMonth());
    }

    BudgetPeriod next() {
        return containing(end.plusDays(1), start.getDayOfMonth());
    }
}
