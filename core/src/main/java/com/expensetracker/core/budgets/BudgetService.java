package com.expensetracker.core.budgets;

import com.expensetracker.core.auth.UserDirectory;
import com.expensetracker.core.auth.UserSettings;
import com.expensetracker.core.budgets.BudgetDtos.BudgetOverview;
import com.expensetracker.core.budgets.BudgetDtos.BudgetProgress;
import com.expensetracker.core.budgets.BudgetDtos.CategorySummary;
import com.expensetracker.core.budgets.BudgetDtos.CreateBudgetRequest;
import com.expensetracker.core.budgets.BudgetDtos.PeriodInfo;
import com.expensetracker.core.budgets.BudgetDtos.Status;
import com.expensetracker.core.budgets.BudgetDtos.UpdateBudgetRequest;
import com.expensetracker.core.categories.CategoryDirectory;
import com.expensetracker.core.categories.CategoryKind;
import com.expensetracker.core.categories.CategoryRef;
import com.expensetracker.core.notifications.Notifications;
import com.expensetracker.core.shared.ApiException;
import com.expensetracker.core.shared.Money;
import com.expensetracker.core.shared.NotFoundException;
import com.expensetracker.core.transactions.SpendingReader;
import java.text.NumberFormat;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Currency;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
class BudgetService {

    private static final int NEAR_LIMIT_PERCENT = 80;
    private static final Locale INDIA = Locale.forLanguageTag("en-IN");

    private final BudgetRepository budgets;
    private final ThresholdHits hits;
    private final UserDirectory users;
    private final CategoryDirectory categories;
    private final SpendingReader spending;
    private final Notifications notifications;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    BudgetService(BudgetRepository budgets, ThresholdHits hits, UserDirectory users, CategoryDirectory categories,
            SpendingReader spending, Notifications notifications, ApplicationEventPublisher events, Clock clock) {
        this.budgets = budgets;
        this.hits = hits;
        this.users = users;
        this.categories = categories;
        this.spending = spending;
        this.notifications = notifications;
        this.events = events;
        this.clock = clock;
    }

    @Transactional
    BudgetProgress create(UUID userId, CreateBudgetRequest request) {
        UserSettings settings = users.settings(userId);
        UUID categoryId = request.categoryId();
        if (categoryId != null) {
            CategoryRef category = categories.requireUsable(userId, categoryId);
            if (category.kind() != CategoryKind.EXPENSE) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "BUDGET_NOT_EXPENSE",
                        "Budgets can only be set on expense categories.");
            }
        }
        boolean exists = categoryId == null
                ? budgets.findByUserIdAndCategoryIdIsNull(userId).isPresent()
                : budgets.findByUserIdAndCategoryId(userId, categoryId).isPresent();
        if (exists) {
            throw new ApiException(HttpStatus.CONFLICT, "BUDGET_EXISTS",
                    categoryId == null ? "You already have an overall budget." : "That category already has a budget.");
        }
        Currency currency = settings.baseCurrency();
        Budget budget = new Budget(userId, categoryId, amount(request.amount(), currency).minorUnits(),
                currency.getCurrencyCode(), thresholds(request.alertThresholds()), clock.instant());
        // Flushed now: the threshold bookkeeping below writes with plain JDBC and references this row.
        budgets.saveAndFlush(budget);
        events.publishEvent(new BudgetCreated(userId, budget.getId(), categoryId));
        return syncSilently(settings, budget);
    }

    @Transactional
    BudgetProgress update(UUID userId, UUID id, UpdateBudgetRequest request) {
        UserSettings settings = users.settings(userId);
        Budget budget = require(userId, id);
        Currency currency = Currency.getInstance(budget.getCurrency());
        budget.update(amount(request.amount(), currency).minorUnits(), thresholds(request.alertThresholds()),
                clock.instant());
        return syncSilently(settings, budget);
    }

    @Transactional
    void delete(UUID userId, UUID id) {
        budgets.delete(require(userId, id));
    }

    @Transactional
    BudgetOverview overview(UUID userId, LocalDate date) {
        UserSettings settings = users.settings(userId);
        LocalDate today = settings.today(clock);
        BudgetPeriod period = BudgetPeriod.containing(date == null ? today : date, settings.monthStartDay());
        Currency currency = settings.baseCurrency();
        Map<UUID, CategoryRef> refs = categories.all(userId);
        Map<UUID, Long> spent = spending.spentByCategory(userId, currency, period.start(), period.end());

        List<Budget> all = budgets.findByUserIdOrderByCreatedAtAsc(userId);
        Budget overallBudget = all.stream().filter(Budget::isOverall).findFirst().orElse(null);
        Set<UUID> budgeted = all.stream().filter(b -> !b.isOverall()).map(Budget::getCategoryId)
                .collect(Collectors.toSet());

        long total = 0;
        long unbudgeted = 0;
        for (Map.Entry<UUID, Long> entry : spent.entrySet()) {
            CategoryRef ref = entry.getKey() == null ? null : refs.get(entry.getKey());
            if (!countsAsExpense(ref)) {
                continue;
            }
            total += entry.getValue();
            boolean covered = ref != null && (budgeted.contains(ref.id())
                    || (ref.parentId() != null && budgeted.contains(ref.parentId())));
            if (!covered) {
                unbudgeted += entry.getValue();
            }
        }

        Map<String, Map<UUID, Long>> spentByCurrency = new HashMap<>();
        spentByCurrency.put(currency.getCurrencyCode(), spent);
        BudgetProgress overall = null;
        List<BudgetProgress> perCategory = new ArrayList<>();
        for (Budget budget : all) {
            Map<UUID, Long> inCurrency = spentByCurrency.computeIfAbsent(budget.getCurrency(), code ->
                    spending.spentByCategory(userId, Currency.getInstance(code), period.start(), period.end()));
            BudgetProgress progress = progress(budget, spentFor(budget, inCurrency, refs), period, today, refs);
            if (budget.isOverall()) {
                overall = progress;
            } else {
                perCategory.add(progress);
            }
        }
        perCategory.sort(Comparator.comparing((BudgetProgress p) -> p.category().name(), String.CASE_INSENSITIVE_ORDER));

        BudgetPeriod previous = period.previous();
        BudgetPeriod next = period.next();
        PeriodInfo info = new PeriodInfo(period.start(), period.end(), period.days(), period.daysLeft(today),
                period.contains(today), previous.start(), next.start());
        return new BudgetOverview(info, currency.getCurrencyCode(), overall, perCategory,
                decimal(total, currency), total, decimal(unbudgeted, currency), unbudgeted);
    }

    /**
     * Checks the current period's budgets after the user's transactions changed, and sends one in-app alert per
     * budget for the highest threshold newly crossed.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    void evaluateInNewTransaction(UUID userId, Set<LocalDate> changedDates) {
        UserSettings settings = users.settings(userId);
        LocalDate today = settings.today(clock);
        BudgetPeriod period = BudgetPeriod.containing(today, settings.monthStartDay());
        if (changedDates.stream().noneMatch(period::contains)) {
            return;
        }
        List<Budget> all = budgets.findByUserIdOrderByCreatedAtAsc(userId);
        if (all.isEmpty()) {
            return;
        }
        Map<UUID, CategoryRef> refs = categories.all(userId);
        Map<String, Map<UUID, Long>> spentByCurrency = new HashMap<>();
        for (Budget budget : all) {
            Map<UUID, Long> spent = spentByCurrency.computeIfAbsent(budget.getCurrency(), code ->
                    spending.spentByCategory(userId, Currency.getInstance(code), period.start(), period.end()));
            BudgetProgress progress = progress(budget, spentFor(budget, spent, refs), period, today, refs);
            Integer crossed = null;
            for (int threshold : budget.getAlertThresholds()) {
                if (progress.percentUsed() >= threshold
                        && hits.record(budget.getId(), period.start(), threshold, clock.instant())) {
                    crossed = threshold;
                }
            }
            if (crossed != null) {
                alert(budget, progress, period, today, crossed);
            }
        }
    }

    /** When categories merge, the source's budget moves to the target, or adds to the target's budget. */
    @Transactional
    void onCategoriesMerged(UUID userId, UUID sourceId, UUID targetId) {
        budgets.findByUserIdAndCategoryId(userId, sourceId).ifPresent(source -> {
            var target = budgets.findByUserIdAndCategoryId(userId, targetId);
            if (target.isPresent() && target.get().getCurrency().equals(source.getCurrency())) {
                target.get().addAmount(source.getAmountMinor(), clock.instant());
                budgets.delete(source);
            } else if (target.isPresent()) {
                budgets.delete(source);
            } else {
                source.moveTo(targetId, clock.instant());
            }
        });
    }

    /**
     * After a budget is created or changed, records the thresholds it is already past without alerting (the
     * user is looking at the numbers) and re-arms those it is now below.
     */
    private BudgetProgress syncSilently(UserSettings settings, Budget budget) {
        UUID userId = settings.userId();
        LocalDate today = settings.today(clock);
        BudgetPeriod period = BudgetPeriod.containing(today, settings.monthStartDay());
        Map<UUID, CategoryRef> refs = categories.all(userId);
        Map<UUID, Long> spent = spending.spentByCategory(userId, Currency.getInstance(budget.getCurrency()),
                period.start(), period.end());
        BudgetProgress progress = progress(budget, spentFor(budget, spent, refs), period, today, refs);
        hits.forgetAbove(budget.getId(), period.start(), progress.percentUsed());
        for (int threshold : budget.getAlertThresholds()) {
            if (progress.percentUsed() >= threshold) {
                hits.record(budget.getId(), period.start(), threshold, clock.instant());
            }
        }
        return progress;
    }

    private void alert(Budget budget, BudgetProgress progress, BudgetPeriod period, LocalDate today, int threshold) {
        Currency currency = Currency.getInstance(budget.getCurrency());
        String name = budget.isOverall() ? "monthly" : progress.category().name();
        String title = threshold >= 100
                ? (budget.isOverall() ? "You've reached your monthly budget" : "You've reached your " + name + " budget")
                : "You've used " + threshold + "% of your " + name + " budget";
        String body = format(progress.spentMinor(), currency) + " of " + format(progress.amountMinor(), currency)
                + " spent.";
        int daysLeft = period.daysLeft(today);
        if (progress.remainingMinor() > 0 && daysLeft > 0) {
            body += " " + format(progress.remainingMinor(), currency) + " left for " + daysLeft
                    + (daysLeft == 1 ? " day" : " days") + " (" + format(progress.dailyAllowanceMinor(), currency)
                    + " a day).";
        } else if (progress.remainingMinor() < 0) {
            body += " That's " + format(-progress.remainingMinor(), currency) + " over.";
        }
        notifications.inApp(budget.getUserId(), "BUDGET_THRESHOLD", title, body, "/budgets");
        events.publishEvent(new BudgetThresholdCrossed(budget.getUserId(), budget.getId(), budget.getCategoryId(),
                period.start(), threshold, progress.percentUsed()));
    }

    private static long spentFor(Budget budget, Map<UUID, Long> spent, Map<UUID, CategoryRef> refs) {
        long sum = 0;
        for (Map.Entry<UUID, Long> entry : spent.entrySet()) {
            CategoryRef ref = entry.getKey() == null ? null : refs.get(entry.getKey());
            boolean counts = budget.isOverall()
                    ? countsAsExpense(ref)
                    : ref != null && (budget.getCategoryId().equals(ref.id())
                            || budget.getCategoryId().equals(ref.parentId()));
            if (counts) {
                sum += entry.getValue();
            }
        }
        return sum;
    }

    /** Overall spending is expenses plus uncategorized money out; transfers and refunds-as-income are left out. */
    private static boolean countsAsExpense(CategoryRef ref) {
        return ref == null || ref.kind() == CategoryKind.EXPENSE;
    }

    private static BudgetProgress progress(Budget budget, long spentMinor, BudgetPeriod period, LocalDate today,
            Map<UUID, CategoryRef> refs) {
        Currency currency = Currency.getInstance(budget.getCurrency());
        long amount = budget.getAmountMinor();
        long remaining = amount - spentMinor;
        int percent = (int) Math.min(spentMinor * 100 / amount, 9999);
        int daysLeft = period.daysLeft(today);
        long allowance = remaining > 0 && daysLeft > 0 ? remaining / daysLeft : 0;
        int elapsed = period.days() - daysLeft;
        // Spending on a straight line through the period, up to and including today.
        long expected = period.contains(today)
                ? amount * Math.min(elapsed + 1, period.days()) / period.days()
                : (today.isAfter(period.end()) ? amount : 0);
        Status status = spentMinor > amount ? Status.OVER
                : percent >= NEAR_LIMIT_PERCENT ? Status.NEAR_LIMIT
                : Status.ON_TRACK;
        CategorySummary category = budget.isOverall() ? null : CategorySummary.of(refs.get(budget.getCategoryId()));
        return new BudgetProgress(budget.getId(), category, currency.getCurrencyCode(),
                decimal(amount, currency), amount,
                decimal(spentMinor, currency), spentMinor,
                decimal(remaining, currency), remaining,
                percent,
                decimal(allowance, currency), allowance,
                decimal(expected, currency),
                status, budget.getAlertThresholds());
    }

    private Budget require(UUID userId, UUID id) {
        return budgets.findByIdAndUserId(id, userId).orElseThrow(() -> new NotFoundException("Budget"));
    }

    private static Money amount(String value, Currency currency) {
        Money money;
        try {
            money = Money.parse(value, currency);
        } catch (IllegalArgumentException | ArithmeticException e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_AMOUNT", "Amount is not valid.");
        }
        if (money.minorUnits() <= 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_AMOUNT", "Amount must be more than zero.");
        }
        return money;
    }

    private static List<Integer> thresholds(List<Integer> requested) {
        if (requested == null) {
            return Budget.DEFAULT_THRESHOLDS;
        }
        TreeSet<Integer> sorted = new TreeSet<>();
        for (Integer value : requested) {
            if (value == null || value < 1 || value > 200) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_THRESHOLDS",
                        "Alert thresholds must be whole percentages from 1 to 200.");
            }
            sorted.add(value);
        }
        return List.copyOf(sorted);
    }

    private static String decimal(long minor, Currency currency) {
        return Money.ofMinor(minor, currency).toDecimal().toPlainString();
    }

    private static String format(long minor, Currency currency) {
        NumberFormat format = NumberFormat.getCurrencyInstance(INDIA);
        format.setCurrency(currency);
        format.setMaximumFractionDigits(minor % 100 == 0 ? 0 : 2);
        format.setMinimumFractionDigits(minor % 100 == 0 ? 0 : 2);
        return format.format(Money.ofMinor(minor, currency).toDecimal());
    }
}
