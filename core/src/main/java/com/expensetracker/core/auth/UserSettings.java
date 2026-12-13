package com.expensetracker.core.auth;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Currency;
import java.util.UUID;

/** The profile settings other modules need: what "today" and "this month" mean for the user. */
public record UserSettings(UUID userId, Currency baseCurrency, ZoneId timeZone, int monthStartDay) {

    public LocalDate today(Clock clock) {
        return LocalDate.now(clock.withZone(timeZone));
    }
}
