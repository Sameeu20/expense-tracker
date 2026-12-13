package com.expensetracker.core.gamification;

import com.expensetracker.core.budgets.BudgetReader;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Closes finished days for every user with an overall budget. It runs every 15 minutes, so each user's day
 * closes within 15 minutes of their local midnight; closing is idempotent, so extra runs are harmless.
 * With several API instances, add a lock (for example ShedLock) so only one runs it.
 */
@Component
class StreakJob {

    private static final Logger log = LoggerFactory.getLogger(StreakJob.class);

    private final BudgetReader budgets;
    private final StreakService streaks;

    StreakJob(BudgetReader budgets, StreakService streaks) {
        this.budgets = budgets;
        this.streaks = streaks;
    }

    void closeFinishedDays() {
        int failed = 0;
        for (UUID userId : budgets.usersWithOverallBudget()) {
            try {
                streaks.closeFinishedDays(userId);
            } catch (RuntimeException e) {
                failed++;
                log.warn("Closing streak days failed for user {}", userId, e);
            }
        }
        if (failed > 0) {
            log.warn("Streak job finished with {} failures", failed);
        }
    }

    /** The schedule, off in tests so they close days at the times they choose. */
    @Component
    @ConditionalOnProperty(name = "app.gamification.scheduler-enabled", havingValue = "true", matchIfMissing = true)
    static class Schedule {

        private final StreakJob job;

        Schedule(StreakJob job) {
            this.job = job;
        }

        @Scheduled(initialDelayString = "${app.gamification.initial-delay:PT1M}",
                fixedDelayString = "${app.gamification.close-interval:PT15M}")
        void run() {
            job.closeFinishedDays();
        }
    }
}
