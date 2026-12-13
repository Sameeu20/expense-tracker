package com.expensetracker.core.transactions;

import jakarta.persistence.EntityManager;
import jakarta.persistence.Tuple;
import java.time.LocalDate;
import java.util.Currency;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The transactions module's read API for other modules: how much went out, and where. */
@Service
public class SpendingReader {

    private final EntityManager entityManager;

    SpendingReader(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    /**
     * Money spent (debits, deleted ones left out) per category between two dates inclusive, in minor units
     * of one currency. Uncategorized spending is under the {@code null} key.
     */
    @Transactional(readOnly = true)
    public Map<UUID, Long> spentByCategory(UUID userId, Currency currency, LocalDate from, LocalDate to) {
        var rows = entityManager.createQuery("""
                select t.categoryId, sum(t.amountMinor) from Transaction t
                where t.userId = :userId and t.deletedAt is null and t.direction = :debit
                  and t.currency = :currency and t.occurredOn between :from and :to
                group by t.categoryId""", Tuple.class)
                .setParameter("userId", userId)
                .setParameter("debit", Transaction.Direction.DEBIT)
                .setParameter("currency", currency.getCurrencyCode())
                .setParameter("from", from)
                .setParameter("to", to)
                .getResultList();
        Map<UUID, Long> result = new HashMap<>();
        for (Tuple row : rows) {
            result.put(row.get(0, UUID.class), row.get(1, Long.class));
        }
        return result;
    }
}
