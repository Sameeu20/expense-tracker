package com.expensetracker.core.budgets;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Remembers which alert thresholds each budget has crossed in a period, so an alert fires once. */
@Repository
class ThresholdHits {

    private final JdbcClient jdbc;

    ThresholdHits(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Records the hit; {@code true} only the first time for this budget, period and threshold. */
    boolean record(UUID budgetId, LocalDate periodStart, int threshold, Instant now) {
        return jdbc.sql("""
                insert into budget_threshold_hits (budget_id, period_start, threshold, hit_at)
                values (:budgetId, :periodStart, :threshold, :now)
                on conflict do nothing""")
                .param("budgetId", budgetId)
                .param("periodStart", periodStart)
                .param("threshold", threshold)
                .param("now", java.sql.Timestamp.from(now))
                .update() == 1;
    }

    /** Forgets hits above the given percentage, so raising a budget re-arms its alerts. */
    void forgetAbove(UUID budgetId, LocalDate periodStart, int percentUsed) {
        jdbc.sql("delete from budget_threshold_hits where budget_id = :budgetId and period_start = :periodStart "
                + "and threshold > :percent")
                .param("budgetId", budgetId)
                .param("periodStart", periodStart)
                .param("percent", percentUsed)
                .update();
    }
}
