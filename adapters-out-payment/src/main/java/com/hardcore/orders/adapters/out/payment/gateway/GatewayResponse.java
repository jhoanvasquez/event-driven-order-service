package com.hardcore.orders.adapters.out.payment.gateway;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * The gateway's response model. {@code status} is {@code APPROVED} or {@code DECLINED}; the other
 * fields depend on the outcome. Lives in the adapter; the ACL maps it to a domain result.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record GatewayResponse(String status, String transactionId, String reason) {}
