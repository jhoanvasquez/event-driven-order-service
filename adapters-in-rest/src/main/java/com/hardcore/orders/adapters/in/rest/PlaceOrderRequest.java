package com.hardcore.orders.adapters.in.rest;

import com.hardcore.orders.application.port.in.PlaceOrderCommand;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;

/** Request body for {@code POST /orders}. Validated by Bean Validation before it reaches the use case. */
public record PlaceOrderRequest(@NotEmpty @Valid List<Line> lines) {

    public record Line(
            @NotBlank String sku,
            @Positive int quantity,
            @NotNull @Valid Money unitPrice) {}

    public record Money(
            @NotNull @DecimalMin("0.00") BigDecimal amount,
            @NotBlank @Size(min = 3, max = 3) String currency) {}

    /** Map the validated request into the application command's line form. */
    List<PlaceOrderCommand.Line> toCommandLines() {
        return lines.stream()
                .map(l -> new PlaceOrderCommand.Line(l.sku(), l.quantity(), l.unitPrice().amount(), l.unitPrice().currency()))
                .toList();
    }
}
