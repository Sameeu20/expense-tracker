package com.expensetracker.core.reports;

import com.expensetracker.core.auth.UserDirectory;
import com.expensetracker.core.auth.UserSettings;
import com.expensetracker.core.budgets.BudgetReader;
import com.expensetracker.core.budgets.PeriodRange;
import com.expensetracker.core.categories.CategoryDirectory;
import com.expensetracker.core.categories.CategoryKind;
import com.expensetracker.core.categories.CategoryRef;
import com.expensetracker.core.reports.ReportDtos.CategorySpend;
import com.expensetracker.core.reports.ReportDtos.DaySpend;
import com.expensetracker.core.reports.ReportDtos.MerchantSpend;
import com.expensetracker.core.reports.ReportDtos.MonthTotals;
import com.expensetracker.core.reports.ReportDtos.Monthly;
import com.expensetracker.core.reports.ReportDtos.Summary;
import com.expensetracker.core.shared.ApiException;
import com.expensetracker.core.shared.Money;
import com.expensetracker.core.transactions.SpendingReader;
import com.expensetracker.core.transactions.SpendingReader.DayTotal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Currency;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class ReportService {

    static final int MAX_DAYS = 366;
    static final int TOP_MERCHANTS = 5;

    private final SpendingReader spending;
    private final CategoryDirectory categories;
    private final BudgetReader budgets;
    private final UserDirectory users;
    private final Clock clock;

    ReportService(SpendingReader spending, CategoryDirectory categories, BudgetReader budgets, UserDirectory users,
            Clock clock) {
        this.spending = spending;
        this.categories = categories;
        this.budgets = budgets;
        this.users = users;
        this.clock = clock;
    }

    /** Defaults to the current budget month. */
    @Transactional(readOnly = true)
    Summary summary(UUID userId, LocalDate from, LocalDate to) {
        UserSettings settings = users.settings(userId);
        if (from == null || to == null) {
            PeriodRange current = budgets.periodsEndingWith(userId, settings.today(clock), 1).getFirst();
            from = from == null ? current.start() : from;
            to = to == null ? current.end() : to;
        }
        if (to.isBefore(from) || ChronoUnit.DAYS.between(from, to) >= MAX_DAYS) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_RANGE",
                    "Pick a range of up to a year with the start before the end.");
        }
        Currency currency = settings.baseCurrency();
        Map<UUID, CategoryRef> refs = categories.all(userId);
        List<DayTotal> rows = spending.dayTotals(userId, currency, from, to);

        long spent = 0;
        long received = 0;
        long count = 0;
        Map<UUID, Long> byCategory = new HashMap<>();
        TreeMap<LocalDate, Long> byDay = new TreeMap<>();
        for (DayTotal row : rows) {
            CategoryRef ref = row.categoryId() == null ? null : refs.get(row.categoryId());
            if (ref != null && ref.kind() == CategoryKind.TRANSFER) {
                continue;
            }
            count += row.count();
            if (row.debit() && (ref == null || ref.kind() == CategoryKind.EXPENSE)) {
                spent += row.amountMinor();
                byCategory.merge(row.categoryId(), row.amountMinor(), Long::sum);
                byDay.merge(row.day(), row.amountMinor(), Long::sum);
            } else if (!row.debit() && (ref == null || ref.kind() == CategoryKind.INCOME)) {
                received += row.amountMinor();
            }
        }

        List<DaySpend> daily = new ArrayList<>();
        LocalDate lastDay = to.isAfter(settings.today(clock)) ? settings.today(clock) : to;
        for (LocalDate day = from; !day.isAfter(lastDay); day = day.plusDays(1)) {
            long amount = byDay.getOrDefault(day, 0L);
            daily.add(new DaySpend(day, decimal(amount, currency), amount));
        }

        Set<UUID> transfers = refs.values().stream().filter(r -> r.kind() == CategoryKind.TRANSFER)
                .map(CategoryRef::id).collect(Collectors.toSet());
        List<MerchantSpend> merchants = spending.topMerchants(userId, currency, from, to, transfers, TOP_MERCHANTS)
                .stream()
                .map(m -> new MerchantSpend(m.merchant(), decimal(m.amountMinor(), currency), m.amountMinor(),
                        m.count()))
                .toList();

        return new Summary(from, to, currency.getCurrencyCode(), decimal(spent, currency), spent,
                decimal(received, currency), received, count, rollUp(byCategory, refs, spent, currency), daily,
                merchants);
    }

    /** Spent and received per budget month, oldest first, ending with the current one. */
    @Transactional(readOnly = true)
    Monthly monthly(UUID userId, int months) {
        if (months < 1 || months > 24) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_RANGE", "Pick between 1 and 24 months.");
        }
        UserSettings settings = users.settings(userId);
        Currency currency = settings.baseCurrency();
        List<PeriodRange> periods = budgets.periodsEndingWith(userId, settings.today(clock), months);
        Map<UUID, CategoryRef> refs = categories.all(userId);
        List<DayTotal> rows = spending.dayTotals(userId, currency, periods.getFirst().start(), periods.getLast().end());

        Map<PeriodRange, long[]> totals = new LinkedHashMap<>();
        periods.forEach(p -> totals.put(p, new long[2]));
        int index = 0;
        for (DayTotal row : rows) {
            while (row.day().isAfter(periods.get(index).end())) {
                index++;
            }
            CategoryRef ref = row.categoryId() == null ? null : refs.get(row.categoryId());
            long[] sums = totals.get(periods.get(index));
            if (row.debit() && (ref == null || ref.kind() == CategoryKind.EXPENSE)) {
                sums[0] += row.amountMinor();
            } else if (!row.debit() && (ref == null || ref.kind() == CategoryKind.INCOME)) {
                sums[1] += row.amountMinor();
            }
        }
        List<MonthTotals> result = new ArrayList<>();
        totals.forEach((p, sums) -> result.add(new MonthTotals(p.start(), p.end(), decimal(sums[0], currency),
                sums[0], decimal(sums[1], currency), sums[1])));
        return new Monthly(currency.getCurrencyCode(), result);
    }

    /** Groups subcategories under their parent; biggest first, uncategorized last. */
    private static List<CategorySpend> rollUp(Map<UUID, Long> byCategory, Map<UUID, CategoryRef> refs, long total,
            Currency currency) {
        Map<UUID, Long> parentTotals = new HashMap<>();
        Map<UUID, Map<UUID, Long>> children = new HashMap<>();
        long uncategorized = 0;
        for (Map.Entry<UUID, Long> entry : byCategory.entrySet()) {
            CategoryRef ref = entry.getKey() == null ? null : refs.get(entry.getKey());
            if (ref == null) {
                uncategorized += entry.getValue();
                continue;
            }
            UUID top = ref.parentId() == null ? ref.id() : ref.parentId();
            parentTotals.merge(top, entry.getValue(), Long::sum);
            if (ref.parentId() != null) {
                children.computeIfAbsent(top, k -> new HashMap<>()).merge(ref.id(), entry.getValue(), Long::sum);
            }
        }
        List<CategorySpend> result = new ArrayList<>();
        parentTotals.entrySet().stream()
                .sorted(Map.Entry.<UUID, Long>comparingByValue().reversed())
                .forEach(entry -> {
                    CategoryRef parent = refs.get(entry.getKey());
                    List<CategorySpend> subs = children.getOrDefault(entry.getKey(), Map.of()).entrySet().stream()
                            .sorted(Map.Entry.<UUID, Long>comparingByValue().reversed())
                            .map(c -> spend(refs.get(c.getKey()), parent.colour(), c.getValue(), total, currency,
                                    List.of()))
                            .toList();
                    result.add(spend(parent, parent.colour(), entry.getValue(), total, currency, subs));
                });
        if (uncategorized > 0) {
            result.add(new CategorySpend(null, "Uncategorized", null, decimal(uncategorized, currency), uncategorized,
                    share(uncategorized, total), List.of()));
        }
        result.sort(Comparator.comparing((CategorySpend c) -> c.id() == null));
        return result;
    }

    private static CategorySpend spend(CategoryRef ref, String colour, long amount, long total, Currency currency,
            List<CategorySpend> children) {
        return new CategorySpend(ref.id(), ref.name(), ref.colour() != null ? ref.colour() : colour,
                decimal(amount, currency), amount, share(amount, total), children);
    }

    private static int share(long amount, long total) {
        return total == 0 ? 0 : (int) Math.round(amount * 100.0 / total);
    }

    private static String decimal(long minor, Currency currency) {
        return Money.ofMinor(minor, currency).toDecimal().toPlainString();
    }
}
