package com.expensetracker.core.shared;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Currency;
import java.util.Objects;

/**
 * An amount of money held as integer minor units (paise for INR), never as a floating point number.
 */
public record Money(long minorUnits, Currency currency) implements Comparable<Money> {

    public static final Currency INR = Currency.getInstance("INR");

    public Money {
        Objects.requireNonNull(currency, "currency");
    }

    public static Money ofMinor(long minorUnits, Currency currency) {
        return new Money(minorUnits, currency);
    }

    public static Money inr(long rupees, int paise) {
        if (paise < 0 || paise > 99) {
            throw new IllegalArgumentException("paise must be between 0 and 99");
        }
        long sign = rupees < 0 ? -1 : 1;
        return new Money(Math.addExact(Math.multiplyExact(rupees, 100), sign * paise), INR);
    }

    /** Parses a decimal amount such as "1234.50"; more decimals than the currency allows is an error. */
    public static Money parse(String amount, Currency currency) {
        BigDecimal value = new BigDecimal(amount.trim());
        BigDecimal minor = value.movePointRight(currency.getDefaultFractionDigits())
                .setScale(0, RoundingMode.UNNECESSARY);
        return new Money(minor.longValueExact(), currency);
    }

    public static Money zero(Currency currency) {
        return new Money(0, currency);
    }

    public Money plus(Money other) {
        requireSameCurrency(other);
        return new Money(Math.addExact(minorUnits, other.minorUnits), currency);
    }

    public Money minus(Money other) {
        requireSameCurrency(other);
        return new Money(Math.subtractExact(minorUnits, other.minorUnits), currency);
    }

    public boolean isNegative() {
        return minorUnits < 0;
    }

    public BigDecimal toDecimal() {
        return BigDecimal.valueOf(minorUnits, currency.getDefaultFractionDigits());
    }

    @Override
    public int compareTo(Money other) {
        requireSameCurrency(other);
        return Long.compare(minorUnits, other.minorUnits);
    }

    @Override
    public String toString() {
        return currency.getCurrencyCode() + " " + toDecimal().toPlainString();
    }

    private void requireSameCurrency(Money other) {
        if (!currency.equals(other.currency)) {
            throw new IllegalArgumentException(
                    "Currency mismatch: " + currency.getCurrencyCode() + " vs " + other.currency.getCurrencyCode());
        }
    }
}
