package com.hardcore.orders.adapters.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.math.BigDecimal;

/** Embeddable persistence model for an order line (a row in the {@code order_lines} table). */
@Embeddable
class OrderLineData {

    @Column(name = "sku", nullable = false, length = 100)
    private String sku;

    @Column(name = "quantity", nullable = false)
    private int quantity;

    @Column(name = "unit_price_amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal unitPriceAmount;

    @Column(name = "unit_price_currency", nullable = false, length = 3)
    private String unitPriceCurrency;

    protected OrderLineData() {
        // required by JPA
    }

    OrderLineData(String sku, int quantity, BigDecimal unitPriceAmount, String unitPriceCurrency) {
        this.sku = sku;
        this.quantity = quantity;
        this.unitPriceAmount = unitPriceAmount;
        this.unitPriceCurrency = unitPriceCurrency;
    }

    String getSku() {
        return sku;
    }

    int getQuantity() {
        return quantity;
    }

    BigDecimal getUnitPriceAmount() {
        return unitPriceAmount;
    }

    String getUnitPriceCurrency() {
        return unitPriceCurrency;
    }
}
