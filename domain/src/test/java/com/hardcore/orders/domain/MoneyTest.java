package com.hardcore.orders.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.Currency;
import org.junit.jupiter.api.Test;

class MoneyTest {

    private static final Currency USD = Currency.getInstance("USD");

    @Test
    void normalises_scale_to_the_currency_fraction_digits() {
        assertThat(Money.of("10", "USD")).isEqualTo(Money.of("10.00", "USD"));
        assertThat(Money.of("10", "USD").amount()).isEqualByComparingTo(new BigDecimal("10.00"));
    }

    @Test
    void rounds_half_even() {
        assertThat(Money.of("1.005", "USD").amount()).isEqualByComparingTo("1.00");
        assertThat(Money.of("1.015", "USD").amount()).isEqualByComparingTo("1.02");
    }

    @Test
    void rejects_null_amount_and_currency() {
        assertThatThrownBy(() -> new Money(null, USD)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new Money(BigDecimal.ONE, null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void rejects_a_negative_amount() {
        assertThatThrownBy(() -> Money.of("-0.01", "USD"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining(">= 0");
    }

    @Test
    void accepts_exactly_zero() {
        // Boundary: amount == 0 is allowed; only amount < 0 is rejected.
        assertThat(Money.of("0.00", "USD")).isEqualTo(Money.zero(USD));
    }

    @Test
    void zero_is_the_additive_identity() {
        Money ten = Money.of("10.00", "USD");
        assertThat(ten.plus(Money.zero(USD))).isEqualTo(ten);
    }

    @Test
    void plus_adds_within_the_same_currency() {
        assertThat(Money.of("10.00", "USD").plus(Money.of("5.50", "USD")))
                .isEqualTo(Money.of("15.50", "USD"));
    }

    @Test
    void plus_rejects_a_currency_mismatch() {
        assertThatThrownBy(() -> Money.of("10.00", "USD").plus(Money.of("10.00", "EUR")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("currency mismatch");
    }

    @Test
    void times_multiplies_by_a_non_negative_factor() {
        assertThat(Money.of("5.50", "USD").times(3)).isEqualTo(Money.of("16.50", "USD"));
        assertThat(Money.of("5.50", "USD").times(0)).isEqualTo(Money.zero(USD));
    }

    @Test
    void times_rejects_a_negative_factor() {
        assertThatThrownBy(() -> Money.of("5.50", "USD").times(-1))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void toString_shows_amount_and_currency_code() {
        assertThat(Money.of("25.50", "USD")).hasToString("25.50 USD");
    }
}
