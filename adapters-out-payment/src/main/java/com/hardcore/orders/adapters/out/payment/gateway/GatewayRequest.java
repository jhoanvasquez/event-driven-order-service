package com.hardcore.orders.adapters.out.payment.gateway;

import java.math.BigDecimal;

/** The gateway's request model. Lives in the adapter; never leaks into the domain. */
public record GatewayRequest(String orderId, BigDecimal amount, String currency) {}
