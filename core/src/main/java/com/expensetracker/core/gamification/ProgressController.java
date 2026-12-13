package com.expensetracker.core.gamification;

import com.expensetracker.core.gamification.ProgressDtos.Day;
import com.expensetracker.core.gamification.ProgressDtos.Progress;
import com.expensetracker.core.gamification.ProgressDtos.Streak;
import com.expensetracker.core.gamification.ProgressDtos.Today;
import com.expensetracker.core.gamification.ProgressDtos.Xp;
import com.expensetracker.core.gamification.ProgressDtos.XpEntry;
import com.expensetracker.core.gamification.StreakStore.DayRow;
import com.expensetracker.core.gamification.StreakStore.State;
import com.expensetracker.core.shared.CurrentUser;
import com.expensetracker.core.shared.Money;
import java.time.LocalDate;
import java.util.Currency;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/progress")
class ProgressController {

    private static final int DAYS_SHOWN = 30;
    private static final int XP_SHOWN = 20;

    private final StreakService streaks;
    private final StreakStore store;

    ProgressController(StreakService streaks, StreakStore store) {
        this.streaks = streaks;
        this.store = store;
    }

    /** Streak, today's allowance, XP and level, the last 30 days and recent XP. Closes any finished days first. */
    @GetMapping
    Progress progress(@AuthenticationPrincipal Jwt jwt) {
        UUID userId = CurrentUser.id(jwt);
        streaks.closeFinishedDays(userId);
        LocalDate today = streaks.today(userId);
        Optional<DayRow> todayRow = streaks.ensureToday(userId, today);
        State state = store.state(userId);

        Today live = todayRow.map(row -> {
            Currency currency = Currency.getInstance(row.currency());
            long spent = streaks.spentOn(userId, row);
            long left = row.allowanceMinor() - spent;
            return new Today(today, row.currency(), decimal(row.allowanceMinor(), currency), row.allowanceMinor(),
                    decimal(spent, currency), spent, decimal(left, currency), left, spent <= row.allowanceMinor());
        }).orElse(null);
        Streak streak = new Streak(live != null, state.current(), state.best(), state.freezes(),
                StreakRules.MAX_FREEZES, StreakService.GRACE_DAYS, live);

        long total = store.totalXp(userId);
        Levels.Level level = Levels.of(total);
        Xp xp = new Xp(total, level.number(), level.name(), level.startXp(), level.nextXp());

        List<Day> days = store.daysFrom(userId, today.minusDays(DAYS_SHOWN - 1)).stream()
                .map(row -> {
                    Currency currency = Currency.getInstance(row.currency());
                    boolean open = !row.closed();
                    long spent = open && live != null && row.day().equals(today) ? live.spentMinor() : row.spentMinor();
                    return new Day(row.day(), open ? "OPEN" : String.valueOf(row.result()),
                            decimal(row.allowanceMinor(), currency), decimal(spent, currency));
                })
                .toList();
        List<XpEntry> recent = store.recentXp(userId, XP_SHOWN).stream()
                .map(x -> new XpEntry(x.reason(), x.amount(), x.day(), x.createdAt()))
                .toList();
        return new Progress(streak, xp, days, recent);
    }

    private static String decimal(long minor, Currency currency) {
        return Money.ofMinor(minor, currency).toDecimal().toPlainString();
    }
}
