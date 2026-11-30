package com.hardcore.orders.adapters.in.rest;

import com.hardcore.orders.application.port.in.GetOrder;
import com.hardcore.orders.application.port.in.PlaceOrder;
import com.hardcore.orders.application.port.in.PlaceOrderCommand;
import com.hardcore.orders.domain.CorrelationId;
import com.hardcore.orders.domain.OrderId;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST entry point for orders. Controllers call use-case ports only — never repositories.
 *
 * <p>{@code POST /orders} requires an {@code Idempotency-Key} header so client retries are safe, and
 * propagates an optional {@code X-Correlation-Id} (one is generated if absent).
 */
@RestController
@RequestMapping("/orders")
public class OrderController {

    private final PlaceOrder placeOrder;
    private final GetOrder getOrder;

    public OrderController(PlaceOrder placeOrder, GetOrder getOrder) {
        this.placeOrder = placeOrder;
        this.getOrder = getOrder;
    }

    @PostMapping
    public ResponseEntity<OrderResponse> place(
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @RequestHeader(value = "X-Correlation-Id", required = false) String correlationHeader,
            @Valid @RequestBody PlaceOrderRequest request) {

        CorrelationId correlationId =
                correlationHeader == null ? CorrelationId.newId() : CorrelationId.of(correlationHeader);

        OrderId id =
                placeOrder.place(
                        new PlaceOrderCommand(idempotencyKey, correlationId, request.toCommandLines()));

        OrderResponse body =
                getOrder.getById(id).map(OrderResponse::from).orElseThrow(); // just created
        return ResponseEntity.created(URI.create("/orders/" + id)).body(body);
    }

    @GetMapping("/{id}")
    public OrderResponse get(@PathVariable UUID id) {
        return getOrder
                .getById(new OrderId(id))
                .map(OrderResponse::from)
                .orElseThrow(() -> new OrderNotFoundException(id));
    }
}
