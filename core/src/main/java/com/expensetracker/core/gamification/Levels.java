package com.expensetracker.core.gamification;

/** Levels from total XP: reaching level n takes 100 × (n − 1)^1.5 XP, so early levels come fast. */
final class Levels {

    record Level(int number, String name, int startXp, int nextXp) {
    }

    private Levels() {
    }

    static int xpFor(int level) {
        return level <= 1 ? 0 : (int) Math.round(100 * Math.pow(level - 1, 1.5));
    }

    static Level of(long totalXp) {
        int level = 1;
        while (xpFor(level + 1) <= totalXp) {
            level++;
        }
        return new Level(level, name(level), xpFor(level), xpFor(level + 1));
    }

    static String name(int level) {
        if (level >= 20) {
            return "Finance Sage";
        }
        if (level >= 10) {
            return "Money Ninja";
        }
        if (level >= 5) {
            return "Budget Keeper";
        }
        return "Saver Sprout";
    }
}
