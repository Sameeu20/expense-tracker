package com.expensetracker.core.transactions;

import com.expensetracker.core.categories.CategoryDirectory;
import com.expensetracker.core.categories.CategoryRef;
import com.expensetracker.core.categories.CategoryKind;
import com.expensetracker.core.shared.ApiException;
import com.expensetracker.core.shared.Money;
import com.expensetracker.core.shared.NotFoundException;
import com.expensetracker.core.transactions.TransactionDtos.Totals;
import com.expensetracker.core.transactions.TransactionDtos.TransactionPage;
import com.expensetracker.core.transactions.TransactionDtos.TransactionRequest;
import com.expensetracker.core.transactions.TransactionDtos.TransactionResponse;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Tuple;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Root;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Currency;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.HashSet;
import java.util.Set;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class TransactionService {

    static final int MAX_PAGE_SIZE = 100;

    private final TransactionRepository transactions;
    private final CategoryDirectory categories;
    private final EntityManager entityManager;
    private final Clock clock;
    private final ApplicationEventPublisher events;

    TransactionService(TransactionRepository transactions, CategoryDirectory categories, EntityManager entityManager,
            Clock clock, ApplicationEventPublisher events) {
        this.transactions = transactions;
        this.categories = categories;
        this.entityManager = entityManager;
        this.clock = clock;
        this.events = events;
    }

    @Transactional
    TransactionResponse create(UUID userId, TransactionRequest request) {
        Transaction transaction = new Transaction(userId, Transaction.Source.MANUAL, clock.instant());
        fill(transaction, userId, request);
        transactions.save(transaction);
        changed(userId, Set.of(transaction.getOccurredOn()));
        return toResponse(userId, transaction);
    }

    @Transactional
    TransactionResponse update(UUID userId, UUID id, TransactionRequest request) {
        Transaction transaction = requireActive(userId, id);
        LocalDate before = transaction.getOccurredOn();
        fill(transaction, userId, request);
        changed(userId, new HashSet<>(java.util.Arrays.asList(before, transaction.getOccurredOn())));
        return toResponse(userId, transaction);
    }

    @Transactional(readOnly = true)
    TransactionResponse get(UUID userId, UUID id) {
        return toResponse(userId, requireActive(userId, id));
    }

    /** Soft delete, so the client can offer undo and past days can be re-evaluated for streaks later. */
    @Transactional
    void delete(UUID userId, UUID id) {
        Transaction transaction = requireActive(userId, id);
        transaction.delete(clock.instant());
        changed(userId, Set.of(transaction.getOccurredOn()));
    }

    @Transactional
    TransactionResponse restore(UUID userId, UUID id) {
        Transaction transaction = transactions.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new NotFoundException("Transaction"));
        transaction.restore(clock.instant());
        changed(userId, Set.of(transaction.getOccurredOn()));
        return toResponse(userId, transaction);
    }

    @Transactional
    TransactionPage list(TransactionFilter filter, int page, int size, String sort) {
        Specification<Transaction> spec = (root, query, cb) -> filter.toPredicate(root, cb);
        PageRequest pageable = PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, MAX_PAGE_SIZE), sortOf(sort));
        Page<Transaction> result = transactions.findAll(spec, pageable);
        Map<UUID, CategoryRef> names = categories.all(filter.userId());
        List<TransactionResponse> items = result.getContent().stream()
                .map(t -> TransactionResponse.of(t, t.getCategoryId() == null ? null : names.get(t.getCategoryId())))
                .toList();
        return new TransactionPage(items, result.getNumber(), result.getSize(), result.getTotalElements(),
                result.getTotalPages(), totals(filter));
    }

    /** Re-runs the user's rules over existing transactions; returns how many changed category. */
    @Transactional
    int applyRules(UUID userId, boolean onlyUncategorized) {
        CategoryDirectory.RuleMatcher matcher = categories.matcher(userId);
        Instant now = clock.instant();
        Set<LocalDate> dates = new HashSet<>();
        int updated = 0;
        for (Transaction t : transactions.findForRules(userId, onlyUncategorized)) {
            UUID suggested = matcher.match(t.getMerchant(), t.getNote()).orElse(null);
            if (suggested != null && !suggested.equals(t.getCategoryId())) {
                t.categorize(suggested, now);
                dates.add(t.getOccurredOn());
                updated++;
            }
        }
        if (!dates.isEmpty()) {
            changed(userId, dates);
        }
        return updated;
    }

    /** No change event: a merge moves budgets and transactions together, so totals per budget stay the same. */
    @Transactional
    int moveCategory(UUID userId, UUID sourceId, UUID targetId) {
        return transactions.moveCategory(userId, sourceId, targetId, clock.instant());
    }

    private void changed(UUID userId, Set<LocalDate> dates) {
        events.publishEvent(new TransactionsChanged(userId, Set.copyOf(dates)));
    }

    private void fill(Transaction transaction, UUID userId, TransactionRequest request) {
        Money money;
        try {
            money = request.money();
        } catch (IllegalArgumentException | ArithmeticException e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_AMOUNT", "Amount or currency is not valid.");
        }
        if (money.minorUnits() <= 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_AMOUNT", "Amount must be more than zero.");
        }
        LocalDate latest = LocalDate.now(clock).plusDays(1);
        if (request.occurredOn().isAfter(latest)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "FUTURE_DATE", "The date cannot be in the future.");
        }
        if (request.occurredOn().isBefore(LocalDate.now(clock).minus(20, ChronoUnit.YEARS))) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "DATE_TOO_OLD", "The date is too far in the past.");
        }
        String merchant = blankToNull(request.merchant());
        String note = blankToNull(request.note());
        UUID categoryId = request.categoryId();
        if (categoryId != null) {
            CategoryRef category = categories.requireUsable(userId, categoryId);
            checkKind(category, request.direction());
        } else {
            categoryId = categories.suggestFromRules(userId, merchant, note).orElse(null);
        }
        transaction.apply(request.direction(), money.minorUnits(), money.currency().getCurrencyCode(),
                request.occurredOn(), merchant, note, categoryId,
                request.paymentMethod() == null ? Transaction.PaymentMethod.OTHER : request.paymentMethod(),
                clock.instant());
    }

    /** Money out cannot be filed as income and money in cannot be filed as an expense; transfers go either way. */
    private static void checkKind(CategoryRef category, Transaction.Direction direction) {
        boolean mismatch = (direction == Transaction.Direction.DEBIT && category.kind() == CategoryKind.INCOME)
                || (direction == Transaction.Direction.CREDIT && category.kind() == CategoryKind.EXPENSE);
        if (mismatch) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "CATEGORY_KIND_MISMATCH",
                    direction == Transaction.Direction.DEBIT
                            ? "An expense cannot use an income category."
                            : "Money received cannot use an expense category.");
        }
    }

    private List<Totals> totals(TransactionFilter filter) {
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<Tuple> query = cb.createTupleQuery();
        Root<Transaction> t = query.from(Transaction.class);
        query.multiselect(t.get("currency"), t.get("direction"), cb.sum(t.<Long>get("amountMinor")), cb.count(t))
                .where(filter.toPredicate(t, cb))
                .groupBy(t.get("currency"), t.get("direction"));

        Map<String, long[]> byCurrency = new LinkedHashMap<>();
        for (Tuple row : entityManager.createQuery(query).getResultList()) {
            long[] sums = byCurrency.computeIfAbsent(row.get(0, String.class), c -> new long[3]);
            long sum = row.get(2, Long.class);
            if (row.get(1) == Transaction.Direction.DEBIT) {
                sums[0] += sum;
            } else {
                sums[1] += sum;
            }
            sums[2] += row.get(3, Long.class);
        }
        List<Totals> totals = new ArrayList<>();
        byCurrency.forEach((code, sums) -> {
            Currency currency = Currency.getInstance(code);
            totals.add(new Totals(code,
                    Money.ofMinor(sums[0], currency).toDecimal().toPlainString(),
                    Money.ofMinor(sums[1], currency).toDecimal().toPlainString(),
                    sums[0], sums[1], sums[2]));
        });
        return totals;
    }

    private TransactionResponse toResponse(UUID userId, Transaction t) {
        CategoryRef category = t.getCategoryId() == null ? null : categories.all(userId).get(t.getCategoryId());
        return TransactionResponse.of(t, category);
    }

    private Transaction requireActive(UUID userId, UUID id) {
        return transactions.findByIdAndUserId(id, userId)
                .filter(t -> !t.isDeleted())
                .orElseThrow(() -> new NotFoundException("Transaction"));
    }

    private static Sort sortOf(String sort) {
        return switch (sort == null ? "" : sort) {
            case "date_asc" -> Sort.by(Sort.Order.asc("occurredOn"), Sort.Order.asc("createdAt"));
            case "amount_desc" -> Sort.by(Sort.Order.desc("amountMinor"), Sort.Order.desc("occurredOn"));
            case "amount_asc" -> Sort.by(Sort.Order.asc("amountMinor"), Sort.Order.desc("occurredOn"));
            default -> Sort.by(Sort.Order.desc("occurredOn"), Sort.Order.desc("createdAt"));
        };
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
