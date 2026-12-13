package com.expensetracker.core.transactions;

import com.expensetracker.core.categories.CategoryDirectory;
import com.expensetracker.core.categories.CategoryKind;
import com.expensetracker.core.categories.CategoryRef;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Tuple;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The transactions module's write API for imports: adds many transactions at once with source IMPORT. */
@Service
public class TransactionImporter {

    /** One row to add. {@code paymentMethod} is one of UPI, CARD, CASH, NET_BANKING, WALLET or OTHER. */
    public record ImportLine(LocalDate occurredOn, boolean debit, long amountMinor, String merchant, String note,
            UUID categoryId, String paymentMethod) {
    }

    private final TransactionRepository transactions;
    private final CategoryDirectory categories;
    private final EntityManager entityManager;
    private final Clock clock;
    private final ApplicationEventPublisher events;

    TransactionImporter(TransactionRepository transactions, CategoryDirectory categories, EntityManager entityManager,
            Clock clock, ApplicationEventPublisher events) {
        this.transactions = transactions;
        this.categories = categories;
        this.entityManager = entityManager;
        this.clock = clock;
        this.events = events;
    }

    /**
     * How many active transactions already exist for each day, direction and amount between two dates, keyed by
     * {@link #key}. Used to spot rows that were already added by hand or by an earlier import.
     */
    @Transactional(readOnly = true)
    public Map<String, Integer> existingCounts(UUID userId, String currency, LocalDate from, LocalDate to) {
        Map<String, Integer> counts = new HashMap<>();
        entityManager.createQuery("""
                select t.occurredOn, t.direction, t.amountMinor, count(t) from Transaction t
                where t.userId = :userId and t.deletedAt is null and t.currency = :currency
                  and t.occurredOn between :from and :to
                group by t.occurredOn, t.direction, t.amountMinor""", Tuple.class)
                .setParameter("userId", userId)
                .setParameter("currency", currency)
                .setParameter("from", from)
                .setParameter("to", to)
                .getResultList()
                .forEach(row -> counts.put(key(row.get(0, LocalDate.class), row.get(1) == Transaction.Direction.DEBIT,
                        row.get(2, Long.class)), row.get(3, Long.class).intValue()));
        return counts;
    }

    public static String key(LocalDate day, boolean debit, long amountMinor) {
        return day + "|" + (debit ? "D" : "C") + "|" + amountMinor;
    }

    /**
     * Adds the rows as transactions. A category that is unknown, archived or of the wrong kind is dropped, and
     * the user's merchant rules fill in rows without one. Returns how many were added.
     */
    @Transactional
    public int importAll(UUID userId, String currency, List<ImportLine> lines) {
        Map<UUID, CategoryRef> usable = categories.all(userId);
        CategoryDirectory.RuleMatcher rules = categories.matcher(userId);
        Instant now = clock.instant();
        Set<LocalDate> days = new HashSet<>();
        for (ImportLine line : lines) {
            Transaction.Direction direction = line.debit() ? Transaction.Direction.DEBIT : Transaction.Direction.CREDIT;
            UUID categoryId = fits(usable.get(line.categoryId()), direction) ? line.categoryId() : null;
            if (categoryId == null) {
                categoryId = rules.match(line.merchant(), line.note()).orElse(null);
            }
            Transaction t = new Transaction(userId, Transaction.Source.IMPORT, now);
            t.apply(direction, line.amountMinor(), currency, line.occurredOn(), truncate(line.merchant(), 120),
                    truncate(line.note(), 500), categoryId, paymentMethod(line.paymentMethod()), now);
            transactions.save(t);
            days.add(line.occurredOn());
        }
        if (!days.isEmpty()) {
            events.publishEvent(new TransactionsChanged(userId, Set.copyOf(days)));
        }
        return lines.size();
    }

    private static boolean fits(CategoryRef category, Transaction.Direction direction) {
        if (category == null || category.archived()) {
            return false;
        }
        return direction == Transaction.Direction.DEBIT
                ? category.kind() != CategoryKind.INCOME
                : category.kind() != CategoryKind.EXPENSE;
    }

    private static Transaction.PaymentMethod paymentMethod(String value) {
        try {
            return value == null ? Transaction.PaymentMethod.OTHER : Transaction.PaymentMethod.valueOf(value);
        } catch (IllegalArgumentException e) {
            return Transaction.PaymentMethod.OTHER;
        }
    }

    private static String truncate(String value, int max) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String trimmed = value.strip();
        return trimmed.length() <= max ? trimmed : trimmed.substring(0, max);
    }
}
