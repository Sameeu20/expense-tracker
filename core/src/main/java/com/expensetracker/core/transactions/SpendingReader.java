package com.expensetracker.core.transactions;

import jakarta.persistence.EntityManager;
import jakarta.persistence.Tuple;
import java.time.LocalDate;
import java.util.Currency;
import java.util.HashMap;
import java.util.List;
import java.util.Set;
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

    /** One group of transactions: a day, a category (null if uncategorized) and a direction. */
    public record DayTotal(LocalDate day, UUID categoryId, boolean debit, long amountMinor, long count) {
    }

    public record MerchantTotal(String merchant, long amountMinor, long count) {
    }

    /** Totals per day, category and direction between two dates inclusive, deleted transactions left out. */
    @Transactional(readOnly = true)
    public List<DayTotal> dayTotals(UUID userId, Currency currency, LocalDate from, LocalDate to) {
        return entityManager.createQuery("""
                select t.occurredOn, t.categoryId, t.direction, sum(t.amountMinor), count(t) from Transaction t
                where t.userId = :userId and t.deletedAt is null and t.currency = :currency
                  and t.occurredOn between :from and :to
                group by t.occurredOn, t.categoryId, t.direction
                order by t.occurredOn""", Tuple.class)
                .setParameter("userId", userId)
                .setParameter("currency", currency.getCurrencyCode())
                .setParameter("from", from)
                .setParameter("to", to)
                .getResultList().stream()
                .map(row -> new DayTotal(row.get(0, LocalDate.class), row.get(1, UUID.class),
                        row.get(2) == Transaction.Direction.DEBIT, row.get(3, Long.class), row.get(4, Long.class)))
                .toList();
    }

    /**
     * Where the money went, by merchant name (case ignored), biggest first. Transactions in
     * {@code excludedCategories} (for example transfers) are left out.
     */
    @Transactional(readOnly = true)
    public List<MerchantTotal> topMerchants(UUID userId, Currency currency, LocalDate from, LocalDate to,
            Set<UUID> excludedCategories, int limit) {
        return entityManager.createQuery("""
                select min(t.merchant), sum(t.amountMinor), count(t) from Transaction t
                where t.userId = :userId and t.deletedAt is null and t.direction = :debit
                  and t.currency = :currency and t.occurredOn between :from and :to and t.merchant is not null
                  and (t.categoryId is null or t.categoryId not in :excluded)
                group by lower(t.merchant)
                order by sum(t.amountMinor) desc""", Tuple.class)
                .setParameter("userId", userId)
                .setParameter("debit", Transaction.Direction.DEBIT)
                .setParameter("currency", currency.getCurrencyCode())
                .setParameter("from", from)
                .setParameter("to", to)
                .setParameter("excluded", excludedCategories.isEmpty() ? Set.of(new UUID(0, 0)) : excludedCategories)
                .setMaxResults(limit)
                .getResultList().stream()
                .map(row -> new MerchantTotal(row.get(0, String.class), row.get(1, Long.class), row.get(2, Long.class)))
                .toList();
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

    /** One transaction, for pattern finding. */
    public record Line(LocalDate day, boolean debit, long amountMinor, String merchant, UUID categoryId) {
    }

    /** Active transactions between two dates inclusive, oldest first, at most {@code limit}. */
    @Transactional(readOnly = true)
    public List<Line> lines(UUID userId, Currency currency, LocalDate from, LocalDate to, int limit) {
        return entityManager.createQuery("""
                select t.occurredOn, t.direction, t.amountMinor, t.merchant, t.categoryId from Transaction t
                where t.userId = :userId and t.deletedAt is null and t.currency = :currency
                  and t.occurredOn between :from and :to
                order by t.occurredOn""", Tuple.class)
                .setParameter("userId", userId)
                .setParameter("currency", currency.getCurrencyCode())
                .setParameter("from", from)
                .setParameter("to", to)
                .setMaxResults(limit)
                .getResultList().stream()
                .map(row -> new Line(row.get(0, LocalDate.class), row.get(1) == Transaction.Direction.DEBIT,
                        row.get(2, Long.class), row.get(3, String.class), row.get(4, UUID.class)))
                .toList();
    }
}
