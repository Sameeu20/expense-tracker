package com.expensetracker.core.gamification;

enum DayResult {
    /** Spent at or below the day's allowance (a no-spend day counts). */
    UNDER,
    /** Over the allowance with no freeze left: the streak resets. */
    OVER,
    /** Over the allowance, but a freeze protected the streak. */
    FROZEN
}
