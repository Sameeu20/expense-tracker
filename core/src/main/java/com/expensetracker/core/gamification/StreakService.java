package com.expensetracker.core.gamification;

import com.expensetracker.core.auth.UserDirectory;
import com.expensetracker.core.auth.UserSettings;
import com.expensetracker.core.budgets.BudgetReader;
import com.expensetracker.core.budgets.OverallBudget;
import com.expensetracker.core.gamification.StreakStore.DayRow;
import com.expensetracker.core.gamification.StreakStore.State;
import com.expensetracker.core.notifications.Notifications;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Currency;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Keeps each user's streak days: creates today's row with its allowance, closes finished days, re-evaluates
 * days inside the grace window when their transactions change, and turns the result into streak numbers and XP.
 */
@Service
class StreakService {

    /** Days before today whose spending may still change the streak (late entries, corrections). */
    static final int GRACE_DAYS = 3;
    /** How far back a missed close (for example downtime) is caught up. */
    static final int MAX_CATCH_UP_DAYS = 31;
    static final int FIRST_BUDGET_XP = 30;

    private final StreakStore store;
    private final BudgetReader budgets;
    private final UserDirectory users;
    private final Notifications notifications;
    private final Clock clock;

    StreakService(StreakStore store, BudgetReader budgets, UserDirectory users, Notifications notifications,
            Clock clock) {
        this.store = store;
        this.budgets = budgets;
        this.users = users;
        this.notifications = notifications;
        this.clock = clock;
    }

    LocalDate today(UUID userId) {
        return users.settings(userId).today(clock);
    }

    /** Closes every finished day (normally just yesterday) and updates the streak. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    void closeFinishedDays(UUID userId) {
        LocalDate today = today(userId);
        Optional<OverallBudget> overall = budgets.overall(userId, today);
        if (overall.isPresent()) {
            fillMissedDays(userId, today);
            ensureDay(userId, today, overall.get());
        }
        Instant now = clock.instant();
        boolean changed = false;
        for (LocalDate day : store.openDaysBefore(userId, today)) {
            DayRow row = store.day(userId, day).orElseThrow();
            store.close(userId, day, spentOn(userId, row), now);
            changed = true;
        }
        if (changed) {
            rebuild(userId);
        }
    }

    /** Re-checks closed days inside the grace window after their transactions changed. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    void onTransactionsChanged(UUID userId, Set<LocalDate> dates) {
        LocalDate today = today(userId);
        LocalDate earliest = today.minusDays(GRACE_DAYS);
        Instant now = clock.instant();
        boolean changed = false;
        for (LocalDate day : dates) {
            if (day.isBefore(earliest) || !day.isBefore(today)) {
                continue;
            }
            Optional<DayRow> row = store.day(userId, day).filter(DayRow::closed);
            if (row.isPresent()) {
                long spent = spentOn(userId, row.get());
                if (spent != row.get().spentMinor()) {
                    store.close(userId, day, spent, now);
                    changed = true;
                }
            }
        }
        if (changed) {
            rebuild(userId);
        }
    }

    /** 30 XP the first time the user sets any budget; an overall budget also starts today's streak day. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    void onBudgetCreated(UUID userId, boolean overall) {
        LocalDate today = today(userId);
        long before = store.totalXp(userId);
        store.award(userId, new StreakRules.Award("FIRST_BUDGET", FIRST_BUDGET_XP, "FIRST_BUDGET", today),
                clock.instant());
        notifyLevelUp(userId, before);
        if (overall) {
            budgets.overall(userId, today).ifPresent(b -> ensureDay(userId, today, b));
        }
    }

    /** Today's row, created now with today's allowance if the user has an overall budget. */
    @Transactional
    Optional<DayRow> ensureToday(UUID userId, LocalDate today) {
        Optional<OverallBudget> overall = budgets.overall(userId, today);
        overall.ifPresent(b -> ensureDay(userId, today, b));
        return store.day(userId, today);
    }

    long spentOn(UUID userId, DayRow row) {
        return budgets.expenseSpent(userId, Currency.getInstance(row.currency()), row.day(), row.day());
    }

    private void ensureDay(UUID userId, LocalDate day, OverallBudget budget) {
        if (store.day(userId, day).isPresent()) {
            return;
        }
        long spentBefore = budgets.expenseSpent(userId, budget.currency(), budget.periodStart(), day.minusDays(1));
        int daysLeft = (int) ChronoUnit.DAYS.between(day, budget.periodEnd()) + 1;
        store.createDay(userId, day, budget.currency().getCurrencyCode(),
                StreakRules.allowance(budget.amountMinor(), spentBefore, daysLeft), clock.instant());
    }

    /** If closing was missed (server down), adds the missing days so they count; never before the first day. */
    private void fillMissedDays(UUID userId, LocalDate today) {
        Optional<LocalDate> last = store.lastDayBefore(userId, today);
        if (last.isEmpty()) {
            return;
        }
        LocalDate from = last.get().plusDays(1);
        LocalDate limit = today.minusDays(MAX_CATCH_UP_DAYS);
        if (from.isBefore(limit)) {
            from = limit;
        }
        for (LocalDate day = from; day.isBefore(today); day = day.plusDays(1)) {
            LocalDate d = day;
            budgets.overall(userId, d).ifPresent(b -> ensureDay(userId, d, b));
        }
    }

    /** Replays all closed days and brings results, streak state and streak XP in line; notifies what is new. */
    private void rebuild(UUID userId) {
        Instant now = clock.instant();
        State before = store.state(userId);
        long xpBefore = store.totalXp(userId);
        List<DayRow> rows = store.closedDays(userId);
        StreakRules.Outcome outcome = StreakRules.replay(rows.stream()
                .map(r -> new StreakRules.Day(r.day(), r.allowanceMinor(), r.spentMinor()))
                .toList());

        Map<LocalDate, DayResult> previous = new HashMap<>();
        rows.forEach(r -> previous.put(r.day(), r.result()));
        boolean freezeUsed = false;
        for (Map.Entry<LocalDate, DayResult> entry : outcome.results().entrySet()) {
            DayResult old = previous.get(entry.getKey());
            if (old != entry.getValue()) {
                store.setResult(userId, entry.getKey(), entry.getValue());
                freezeUsed |= old == null && entry.getValue() == DayResult.FROZEN;
            }
        }
        store.saveState(userId, new State(outcome.current(), outcome.best(), outcome.freezes()), now);

        store.removeStreakAwardsExcept(userId,
                outcome.awards().stream().map(StreakRules.Award::key).collect(Collectors.toSet()));
        int newMilestone = 0;
        for (StreakRules.Award award : outcome.awards()) {
            if (store.award(userId, award, now) && award.key().startsWith("STREAK:")) {
                newMilestone = Math.max(newMilestone, outcome.current());
            }
        }

        if (newMilestone > 0 && outcome.current() > before.current()) {
            notifications.inApp(userId, "STREAK_MILESTONE", outcome.current() + "-day streak!",
                    "You've stayed within your daily allowance " + outcome.current() + " days in a row. +"
                            + StreakRules.MILESTONE_XP + " XP"
                            + (outcome.freezes() > before.freezes() ? " and a streak freeze." : "."),
                    "/progress");
        }
        if (freezeUsed) {
            notifications.inApp(userId, "STREAK_FREEZE_USED", "A streak freeze saved your streak",
                    "You went over yesterday's allowance, so we used a freeze. Your " + outcome.current()
                            + "-day streak is safe. Freezes left: " + outcome.freezes() + ".",
                    "/progress");
        }
        notifyLevelUp(userId, xpBefore);
    }

    private void notifyLevelUp(UUID userId, long xpBefore) {
        Levels.Level before = Levels.of(xpBefore);
        Levels.Level after = Levels.of(store.totalXp(userId));
        if (after.number() > before.number()) {
            notifications.inApp(userId, "LEVEL_UP", "Level " + after.number() + ": " + after.name(),
                    "You reached level " + after.number() + ". Keep it up!", "/progress");
        }
    }

    UserSettings settings(UUID userId) {
        return users.settings(userId);
    }
}
