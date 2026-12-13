package com.expensetracker.core.imports;

import com.expensetracker.core.auth.UserDirectory;
import com.expensetracker.core.auth.UserSettings;
import com.expensetracker.core.categories.CategoryDirectory;
import com.expensetracker.core.categories.CategoryRef;
import com.expensetracker.core.imports.IntelClient.PatternLine;
import com.expensetracker.core.shared.CurrentUser;
import com.expensetracker.core.transactions.SpendingReader;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Spending patterns over the last few months: recurring payments, subscriptions, unusual days and short insights.
 * Worked out by the intel service from the user's transactions on each request; nothing is stored.
 */
@RestController
class InsightsController {

    static final int MAX_TRANSACTIONS = 20_000;

    private final IntelClient intel;
    private final SpendingReader spending;
    private final CategoryDirectory categories;
    private final UserDirectory users;
    private final Clock clock;

    InsightsController(IntelClient intel, SpendingReader spending, CategoryDirectory categories, UserDirectory users,
            Clock clock) {
        this.intel = intel;
        this.spending = spending;
        this.categories = categories;
        this.users = users;
        this.clock = clock;
    }

    /** JSON fields are snake_case, as the intel service returns them; amounts are in paise ({@code *_minor}). */
    @GetMapping("/api/v1/insights")
    Map<String, Object> insights(@AuthenticationPrincipal Jwt jwt, @RequestParam(defaultValue = "3") int months) {
        UUID userId = CurrentUser.id(jwt);
        UserSettings settings = users.settings(userId);
        LocalDate today = LocalDate.now(clock.withZone(settings.timeZone()));
        LocalDate from = today.minusMonths(Math.clamp(months, 1, 12)).plusDays(1);
        Map<UUID, CategoryRef> names = categories.all(userId);
        List<PatternLine> lines = spending.lines(userId, settings.baseCurrency(), from, today, MAX_TRANSACTIONS)
                .stream()
                .map(l -> new PatternLine(l.day(), l.merchant(), l.amountMinor(), l.debit() ? "DEBIT" : "CREDIT",
                        l.categoryId() == null || !names.containsKey(l.categoryId()) ? null
                                : topLevel(names, names.get(l.categoryId())).name()))
                .toList();
        return intel.patterns(settings.baseCurrency().getCurrencyCode(), lines);
    }

    /** Insights group by top-level category ("Food & dining", not "Food delivery"). */
    private static CategoryRef topLevel(Map<UUID, CategoryRef> all, CategoryRef category) {
        CategoryRef current = category;
        for (int i = 0; i < 5 && current.parentId() != null && all.containsKey(current.parentId()); i++) {
            current = all.get(current.parentId());
        }
        return current;
    }
}
