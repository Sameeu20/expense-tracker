package com.expensetracker.core.transactions;

import com.expensetracker.core.categories.CategoriesMerged;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
class TransactionEvents {

    private final TransactionService service;

    TransactionEvents(TransactionService service) {
        this.service = service;
    }

    /** Runs inside the merge transaction, so a merge moves every transaction or none. */
    @EventListener
    void on(CategoriesMerged event) {
        service.moveCategory(event.userId(), event.sourceId(), event.targetId());
    }
}
