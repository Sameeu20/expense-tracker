package com.expensetracker.core.budgets;

import com.expensetracker.core.auth.UserDirectory;
import com.expensetracker.core.auth.UserSettings;
import com.expensetracker.core.categories.CategoryDirectory;
import com.expensetracker.core.categories.CategoryKind;
import com.expensetracker.core.categories.CategoryRef;
import com.expensetracker.core.transactions.SpendingReader;
import java.time.LocalDate;
import java.util.Currency;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The budgets module's read API for other modules (the streak engine). */
@Service
public class BudgetReader {

    private final BudgetRepository budgets;
    private final UserDirectory users;
    private final CategoryDirectory categories;
    private final SpendingReader spending;

    BudgetReader(BudgetRepository budgets, UserDirectory users, CategoryDirectory categories, SpendingReader spending) {
        this.budgets = budgets;
        this.users = users;
        this.categories = categories;
        this.spending = spending;
    }

    /** The user's overall budget with the budget month containing {@code day}, if they have one. */
    @Transactional(readOnly = true)
    public Optional<OverallBudget> overall(UUID userId, LocalDate day) {
        UserSettings settings = users.settings(userId);
        BudgetPeriod period = BudgetPeriod.containing(day, settings.monthStartDay());
        return budgets.findByUserIdAndCategoryIdIsNull(userId).map(b -> new OverallBudget(b.getAmountMinor(),
                Currency.getInstance(b.getCurrency()), period.start(), period.end()));
    }

    /** The budget month containing {@code day}, and the {@code count - 1} before it, oldest first. */
    @Transactional(readOnly = true)
    public List<PeriodRange> periodsEndingWith(UUID userId, LocalDate day, int count) {
        BudgetPeriod period = BudgetPeriod.containing(day, users.settings(userId).monthStartDay());
        java.util.LinkedList<PeriodRange> result = new java.util.LinkedList<>();
        for (int i = 0; i < count; i++) {
            result.addFirst(new PeriodRange(period.start(), period.end()));
            period = period.previous();
        }
        return List.copyOf(result);
    }

    /** Users who have an overall budget, so a streak to keep. */
    @Transactional(readOnly = true)
    public List<UUID> usersWithOverallBudget() {
        return budgets.findUserIdsWithOverallBudget();
    }

    /**
     * Spending that counts against the overall budget between two days inclusive: expenses and uncategorized
     * money out, but not transfers.
     */
    @Transactional(readOnly = true)
    public long expenseSpent(UUID userId, Currency currency, LocalDate from, LocalDate to) {
        if (to.isBefore(from)) {
            return 0;
        }
        Map<UUID, CategoryRef> refs = categories.all(userId);
        long sum = 0;
        for (Map.Entry<UUID, Long> entry : spending.spentByCategory(userId, currency, from, to).entrySet()) {
            CategoryRef ref = entry.getKey() == null ? null : refs.get(entry.getKey());
            if (ref == null || ref.kind() == CategoryKind.EXPENSE) {
                sum += entry.getValue();
            }
        }
        return sum;
    }
}
