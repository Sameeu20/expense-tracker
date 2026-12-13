package com.expensetracker.core.gamification;

import static org.assertj.core.api.Assertions.assertThat;

import com.expensetracker.core.gamification.StreakRules.Day;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class StreakRulesTest {

    private static final LocalDate START = LocalDate.of(2027, 3, 1);

    @Test
    void underBudgetDaysExtendTheStreakAndEarnXp() {
        var outcome = StreakRules.replay(days(100, 50, 0, 100));
        assertThat(outcome.current()).isEqualTo(3);
        assertThat(outcome.best()).isEqualTo(3);
        assertThat(outcome.awards()).extracting(StreakRules.Award::key)
                .containsExactly("DAY:2027-03-01", "DAY:2027-03-02", "DAY:2027-03-03");
        assertThat(outcome.results().values()).containsOnly(DayResult.UNDER);
    }

    @Test
    void anOverDayWithoutAFreezeResetsButKeepsTheBest() {
        var outcome = StreakRules.replay(days(100, 10, 10, 500, 10));
        assertThat(outcome.current()).isEqualTo(1);
        assertThat(outcome.best()).isEqualTo(2);
        assertThat(outcome.results().get(START.plusDays(2))).isEqualTo(DayResult.OVER);
    }

    @Test
    void everySevenDaysEarnsAMilestoneAndAFreezeThatProtectsTheNextOverDay() {
        List<Long> spent = new ArrayList<>(List.of(0L, 0L, 0L, 0L, 0L, 0L, 0L, 900L, 0L));
        var outcome = StreakRules.replay(days(100, spent.stream().mapToLong(Long::longValue).toArray()));
        assertThat(outcome.awards()).extracting(StreakRules.Award::key).contains("STREAK:2027-03-07");
        assertThat(outcome.results().get(START.plusDays(7))).isEqualTo(DayResult.FROZEN);
        assertThat(outcome.current()).isEqualTo(8);
        assertThat(outcome.freezes()).isZero();
    }

    @Test
    void freezesAreCappedAtTwo() {
        long[] spent = new long[28];
        var outcome = StreakRules.replay(days(100, spent));
        assertThat(outcome.current()).isEqualTo(28);
        assertThat(outcome.freezes()).isEqualTo(StreakRules.MAX_FREEZES);
        assertThat(outcome.awards().stream().filter(a -> a.key().startsWith("STREAK:"))).hasSize(4);
    }

    @Test
    void allowanceSpreadsWhatIsLeftOverTheDaysLeft() {
        assertThat(StreakRules.allowance(310000, 0, 31)).isEqualTo(10000);
        assertThat(StreakRules.allowance(310000, 110000, 20)).isEqualTo(10000);
        assertThat(StreakRules.allowance(100, 500, 5)).isZero();
    }

    @Test
    void levelsGrowSlowerAsTheyGoUp() {
        assertThat(Levels.of(0).number()).isEqualTo(1);
        assertThat(Levels.of(99).number()).isEqualTo(1);
        assertThat(Levels.of(100).number()).isEqualTo(2);
        assertThat(Levels.of(283).number()).isEqualTo(3);
        assertThat(Levels.of(100).nextXp()).isEqualTo(283);
        assertThat(Levels.of(800).name()).isEqualTo("Budget Keeper");
        assertThat(Levels.of(0).name()).isEqualTo("Saver Sprout");
    }

    private static List<Day> days(long allowance, long... spent) {
        List<Day> days = new ArrayList<>();
        for (int i = 0; i < spent.length; i++) {
            days.add(new Day(START.plusDays(i), allowance, spent[i]));
        }
        return days;
    }
}
