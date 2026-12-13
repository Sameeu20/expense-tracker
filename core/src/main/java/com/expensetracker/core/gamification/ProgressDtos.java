package com.expensetracker.core.gamification;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

final class ProgressDtos {

    private ProgressDtos() {
    }

    /** Today's live numbers: the allowance was fixed this morning; spending is as of now. */
    record Today(LocalDate day, String currency, String allowance, long allowanceMinor, String spent,
            long spentMinor, String left, long leftMinor, boolean onTrack) {
    }

    /** {@code active} is false until the user sets an overall budget. */
    record Streak(boolean active, int current, int best, int freezes, int maxFreezes, int graceDays, Today today) {
    }

    record Xp(long total, int level, String levelName, int levelStartXp, int nextLevelXp) {
    }

    /** {@code result} is UNDER, OVER, FROZEN, or OPEN for today. */
    record Day(LocalDate day, String result, String allowance, String spent) {
    }

    record XpEntry(String reason, int amount, LocalDate day, Instant createdAt) {
    }

    record Progress(Streak streak, Xp xp, List<Day> days, List<XpEntry> recentXp) {
    }
}
