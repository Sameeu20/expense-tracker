package com.expensetracker.core.transactions;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * Filters for listing transactions. {@code categoryIds} already includes subcategories;
 * {@code uncategorized} selects transactions with no category.
 */
record TransactionFilter(
        UUID userId,
        LocalDate from,
        LocalDate to,
        Set<UUID> categoryIds,
        boolean uncategorized,
        Transaction.Direction direction,
        Transaction.PaymentMethod paymentMethod,
        String query,
        Long minAmountMinor,
        Long maxAmountMinor) {

    Predicate toPredicate(Root<Transaction> t, CriteriaBuilder cb) {
        List<Predicate> where = new ArrayList<>();
        where.add(cb.equal(t.get("userId"), userId));
        where.add(cb.isNull(t.get("deletedAt")));
        if (from != null) {
            where.add(cb.greaterThanOrEqualTo(t.get("occurredOn"), from));
        }
        if (to != null) {
            where.add(cb.lessThanOrEqualTo(t.get("occurredOn"), to));
        }
        List<Predicate> categoryMatch = new ArrayList<>();
        if (categoryIds != null && !categoryIds.isEmpty()) {
            categoryMatch.add(t.get("categoryId").in(categoryIds));
        }
        if (uncategorized) {
            categoryMatch.add(cb.isNull(t.get("categoryId")));
        }
        if (!categoryMatch.isEmpty()) {
            where.add(cb.or(categoryMatch.toArray(Predicate[]::new)));
        }
        if (direction != null) {
            where.add(cb.equal(t.get("direction"), direction));
        }
        if (paymentMethod != null) {
            where.add(cb.equal(t.get("paymentMethod"), paymentMethod));
        }
        if (query != null && !query.isBlank()) {
            String like = "%" + escape(query.trim().toLowerCase(Locale.ROOT)) + "%";
            where.add(cb.or(
                    cb.like(cb.lower(cb.coalesce(t.get("merchant"), "")), like, '\\'),
                    cb.like(cb.lower(cb.coalesce(t.get("note"), "")), like, '\\')));
        }
        if (minAmountMinor != null) {
            where.add(cb.greaterThanOrEqualTo(t.get("amountMinor"), minAmountMinor));
        }
        if (maxAmountMinor != null) {
            where.add(cb.lessThanOrEqualTo(t.get("amountMinor"), maxAmountMinor));
        }
        return cb.and(where.toArray(Predicate[]::new));
    }

    private static String escape(String text) {
        return text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
