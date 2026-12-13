package com.expensetracker.core.gamification;

import com.expensetracker.core.budgets.BudgetCreated;
import com.expensetracker.core.transactions.TransactionsChanged;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/** Runs after the triggering change commits; a failure here never undoes the user's edit. */
@Component
class GamificationEvents {

    private static final Logger log = LoggerFactory.getLogger(GamificationEvents.class);

    private final StreakService streaks;

    GamificationEvents(StreakService streaks) {
        this.streaks = streaks;
    }

    @TransactionalEventListener
    void on(TransactionsChanged event) {
        try {
            streaks.onTransactionsChanged(event.userId(), event.dates());
        } catch (RuntimeException e) {
            log.warn("Streak re-check failed for user {}", event.userId(), e);
        }
    }

    @TransactionalEventListener
    void on(BudgetCreated event) {
        try {
            streaks.onBudgetCreated(event.userId(), event.categoryId() == null);
        } catch (RuntimeException e) {
            log.warn("First-budget XP failed for user {}", event.userId(), e);
        }
    }
}
