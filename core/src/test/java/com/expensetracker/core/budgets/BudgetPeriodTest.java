package com.expensetracker.core.budgets;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class BudgetPeriodTest {

    @Test
    void calendarMonthWhenStartDayIsOne() {
        BudgetPeriod period = BudgetPeriod.containing(LocalDate.of(2026, 2, 14), 1);
        assertThat(period.start()).isEqualTo(LocalDate.of(2026, 2, 1));
        assertThat(period.end()).isEqualTo(LocalDate.of(2026, 2, 28));
        assertThat(period.days()).isEqualTo(28);
    }

    @Test
    void salaryCycleStartingOnThe25th() {
        BudgetPeriod before = BudgetPeriod.containing(LocalDate.of(2026, 12, 10), 25);
        assertThat(before.start()).isEqualTo(LocalDate.of(2026, 11, 25));
        assertThat(before.end()).isEqualTo(LocalDate.of(2026, 12, 24));

        BudgetPeriod onTheDay = BudgetPeriod.containing(LocalDate.of(2026, 12, 25), 25);
        assertThat(onTheDay.start()).isEqualTo(LocalDate.of(2026, 12, 25));
        assertThat(onTheDay.end()).isEqualTo(LocalDate.of(2027, 1, 24));
        assertThat(onTheDay.previous()).isEqualTo(before);
        assertThat(before.next()).isEqualTo(onTheDay);
    }

    @Test
    void daysLeftCountsToday() {
        BudgetPeriod period = BudgetPeriod.containing(LocalDate.of(2026, 12, 13), 1);
        assertThat(period.daysLeft(LocalDate.of(2026, 12, 13))).isEqualTo(19);
        assertThat(period.daysLeft(LocalDate.of(2026, 12, 31))).isEqualTo(1);
        assertThat(period.daysLeft(LocalDate.of(2027, 1, 1))).isZero();
        assertThat(period.daysLeft(LocalDate.of(2026, 11, 30))).isEqualTo(31);
    }
}
