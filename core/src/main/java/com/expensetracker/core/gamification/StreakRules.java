package com.expensetracker.core.gamification;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Pure streak rules: replays closed days in order and returns the streak numbers, each day's result and the XP
 * they earn. Replaying from the start keeps corrections within the grace window consistent.
 */
final class StreakRules {

    static final int DAY_XP = 10;
    static final int MILESTONE_DAYS = 7;
    static final int MILESTONE_XP = 50;
    static final int MAX_FREEZES = 2;

    record Day(LocalDate day, long allowanceMinor, long spentMinor) {
    }

    record Award(String key, int amount, String reason, LocalDate day) {
    }

    record Outcome(int current, int best, int freezes, Map<LocalDate, DayResult> results, List<Award> awards) {
    }

    private StreakRules() {
    }

    /** {@code days} must be closed days in date order. Days with no row (no overall budget) neither help nor hurt. */
    static Outcome replay(List<Day> days) {
        int current = 0;
        int best = 0;
        int freezes = 0;
        Map<LocalDate, DayResult> results = new LinkedHashMap<>();
        List<Award> awards = new ArrayList<>();
        for (Day day : days) {
            if (day.spentMinor() <= day.allowanceMinor()) {
                current++;
                best = Math.max(best, current);
                results.put(day.day(), DayResult.UNDER);
                awards.add(new Award("DAY:" + day.day(), DAY_XP, "UNDER_BUDGET_DAY", day.day()));
                if (current % MILESTONE_DAYS == 0) {
                    awards.add(new Award("STREAK:" + day.day(), MILESTONE_XP, "STREAK_MILESTONE", day.day()));
                    freezes = Math.min(freezes + 1, MAX_FREEZES);
                }
            } else if (freezes > 0) {
                freezes--;
                results.put(day.day(), DayResult.FROZEN);
            } else {
                current = 0;
                results.put(day.day(), DayResult.OVER);
            }
        }
        return new Outcome(current, best, freezes, results, awards);
    }

    /** Spending allowed on a day: what is left of the month's budget before that day, spread over the days left. */
    static long allowance(long budgetMinor, long spentBeforeMinor, int daysLeftIncludingToday) {
        long left = budgetMinor - spentBeforeMinor;
        return left <= 0 || daysLeftIncludingToday <= 0 ? 0 : left / daysLeftIncludingToday;
    }
}
