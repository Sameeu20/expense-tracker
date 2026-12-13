package com.expensetracker.core.shared;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Currency;
import org.junit.jupiter.api.Test;

class MoneyTest {

    @Test
    void parsesRupeesIntoPaise() {
        assertThat(Money.parse("1234.50", Money.INR).minorUnits()).isEqualTo(123450);
        assertThat(Money.parse("7", Money.INR).minorUnits()).isEqualTo(700);
    }

    @Test
    void rejectsMoreDecimalsThanTheCurrencyAllows() {
        assertThatThrownBy(() -> Money.parse("10.005", Money.INR)).isInstanceOf(ArithmeticException.class);
    }

    @Test
    void addsAndSubtractsWithoutFloatingPointErrors() {
        Money total = Money.parse("0.10", Money.INR).plus(Money.parse("0.20", Money.INR));
        assertThat(total).isEqualTo(Money.parse("0.30", Money.INR));
        assertThat(total.minus(Money.inr(1, 0)).isNegative()).isTrue();
    }

    @Test
    void refusesToMixCurrencies() {
        Money usd = Money.ofMinor(100, Currency.getInstance("USD"));
        assertThatThrownBy(() -> Money.inr(1, 0).plus(usd)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void formatsWithCurrencyCode() {
        assertThat(Money.inr(1500, 5)).hasToString("INR 1500.05");
    }
}
