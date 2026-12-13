package com.expensetracker.core.budgets;

import com.expensetracker.core.categories.CategoriesMerged;
import com.expensetracker.core.transactions.TransactionsChanged;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
class BudgetEvents {

    private static final Logger log = LoggerFactory.getLogger(BudgetEvents.class);

    private final BudgetService service;

    BudgetEvents(BudgetService service) {
        this.service = service;
    }

    /**
     * Runs after the transaction change commits, in its own database transaction: a failed alert never undoes
     * the user's edit.
     */
    @TransactionalEventListener
    void on(TransactionsChanged event) {
        try {
            service.evaluateInNewTransaction(event.userId(), event.dates());
        } catch (RuntimeException e) {
            log.warn("Budget alert check failed for user {}", event.userId(), e);
        }
    }

    /** Runs inside the merge transaction, so budgets move together with the transactions. */
    @EventListener
    void on(CategoriesMerged event) {
        service.onCategoriesMerged(event.userId(), event.sourceId(), event.targetId());
    }
}
