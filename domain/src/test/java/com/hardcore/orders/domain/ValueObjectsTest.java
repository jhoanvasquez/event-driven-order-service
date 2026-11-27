package com.hardcore.orders.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class ValueObjectsTest {

    @Test
    void quantity_must_be_positive() {
        assertThat(Quantity.of(1).value()).isEqualTo(1);
        assertThatThrownBy(() -> Quantity.of(0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Quantity.of(-5)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void sku_must_not_be_null_or_blank() {
        assertThat(Sku.of("SKU-1").value()).isEqualTo("SKU-1");
        assertThat(Sku.of("SKU-1")).hasToString("SKU-1");
        assertThatThrownBy(() -> new Sku(null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> Sku.of("  ")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void transaction_id_must_not_be_null_or_blank() {
        assertThat(TransactionId.of("tx-123")).hasToString("tx-123");
        assertThatThrownBy(() -> new TransactionId(null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> TransactionId.of("")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void order_line_total_is_unit_price_times_quantity() {
        OrderLine line = OrderLine.of(Sku.of("SKU-1"), Quantity.of(3), Money.of("10.00", "USD"));
        assertThat(line.lineTotal()).isEqualTo(Money.of("30.00", "USD"));
    }

    @Test
    void order_line_rejects_null_parts() {
        assertThatThrownBy(() -> OrderLine.of(null, Quantity.of(1), Money.of("1.00", "USD")))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void ids_parse_and_round_trip() {
        var orderId = OrderId.of("123e4567-e89b-12d3-a456-426614174000");
        assertThat(OrderId.of(orderId.toString())).isEqualTo(orderId);

        var eventId = EventId.newId();
        assertThat(EventId.of(eventId.toString())).isEqualTo(eventId);

        var correlationId = CorrelationId.newId();
        assertThat(CorrelationId.of(correlationId.toString())).isEqualTo(correlationId);
    }
}
