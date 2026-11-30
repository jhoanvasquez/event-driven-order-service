package com.hardcore.orders.application.port.out;

import com.hardcore.orders.domain.OrderId;

/**
 * Outbound (driven) port for generating identifiers. Injected so the use case stays deterministic in
 * tests, where a fake returns preset ids.
 */
public interface IdGenerator {

    OrderId newOrderId();
}
