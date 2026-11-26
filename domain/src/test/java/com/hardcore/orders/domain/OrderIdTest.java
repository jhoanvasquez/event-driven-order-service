package com.hardcore.orders.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class OrderIdTest {

    @Test
    void rejects_null_value() {
        assertThatThrownBy(() -> new OrderId(null))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("OrderId");
    }

    @Test
    void parses_a_uuid_string() {
        UUID uuid = UUID.randomUUID();

        OrderId id = OrderId.of(uuid.toString());

        assertThat(id.value()).isEqualTo(uuid);
        assertThat(id).hasToString(uuid.toString());
    }

    @Test
    void equal_values_are_equal() {
        UUID uuid = UUID.randomUUID();

        assertThat(new OrderId(uuid)).isEqualTo(new OrderId(uuid));
    }
}
