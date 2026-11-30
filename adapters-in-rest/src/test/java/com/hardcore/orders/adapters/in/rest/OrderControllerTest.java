package com.hardcore.orders.adapters.in.rest;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.hardcore.orders.application.port.in.GetOrder;
import com.hardcore.orders.application.port.in.PlaceOrder;
import com.hardcore.orders.domain.CorrelationId;
import com.hardcore.orders.domain.Money;
import com.hardcore.orders.domain.Order;
import com.hardcore.orders.domain.OrderId;
import com.hardcore.orders.domain.OrderLine;
import com.hardcore.orders.domain.Quantity;
import com.hardcore.orders.domain.Sku;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(OrderController.class)
class OrderControllerTest {

    private static final Clock CLOCK =
            Clock.fixed(Instant.parse("2026-11-30T10:00:00Z"), ZoneOffset.UTC);

    @Autowired private MockMvc mvc;

    @MockBean private PlaceOrder placeOrder;
    @MockBean private GetOrder getOrder;

    private static final String VALID_BODY =
            """
            { "lines": [ { "sku": "SKU-1", "quantity": 2,
                           "unitPrice": { "amount": 10.00, "currency": "USD" } } ] }
            """;

    private static Order placedOrder(OrderId id) {
        return Order.place(
                id,
                List.of(OrderLine.of(Sku.of("SKU-1"), Quantity.of(2), Money.of("10.00", "USD"))),
                CorrelationId.newId(),
                CLOCK);
    }

    @Test
    void places_an_order_and_returns_201_with_location() throws Exception {
        OrderId id = new OrderId(UUID.randomUUID());
        given(placeOrder.place(any())).willReturn(id);
        given(getOrder.getById(id)).willReturn(Optional.of(placedOrder(id)));

        mvc.perform(
                        post("/orders")
                                .header("Idempotency-Key", "key-1")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(VALID_BODY))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/orders/" + id))
                .andExpect(jsonPath("$.id").value(id.value().toString()))
                .andExpect(jsonPath("$.status").value("PLACED"))
                .andExpect(jsonPath("$.total.amount").value(20.00))
                .andExpect(jsonPath("$.total.currency").value("USD"));
    }

    @Test
    void rejects_a_request_without_the_idempotency_key_header() throws Exception {
        mvc.perform(post("/orders").contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Validation error"))
                .andExpect(jsonPath("$.detail").value(containsString("Idempotency-Key")));
    }

    @Test
    void rejects_an_order_with_no_lines() throws Exception {
        mvc.perform(
                        post("/orders")
                                .header("Idempotency-Key", "key-1")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{ \"lines\": [] }"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors").isArray());
    }

    @Test
    void returns_an_order_by_id() throws Exception {
        OrderId id = new OrderId(UUID.randomUUID());
        given(getOrder.getById(id)).willReturn(Optional.of(placedOrder(id)));

        mvc.perform(get("/orders/{id}", id.value()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id.value().toString()))
                .andExpect(jsonPath("$.lines[0].sku").value("SKU-1"));
    }

    @Test
    void returns_404_for_an_unknown_order() throws Exception {
        UUID id = UUID.randomUUID();
        given(getOrder.getById(any())).willReturn(Optional.empty());

        mvc.perform(get("/orders/{id}", id))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Order not found"));
    }
}
