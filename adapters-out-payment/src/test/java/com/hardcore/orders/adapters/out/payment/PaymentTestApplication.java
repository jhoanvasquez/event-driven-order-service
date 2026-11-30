package com.hardcore.orders.adapters.out.payment;

import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Configuration anchor for the payment adapter tests. The module has no Spring Boot application of
 * its own, so {@code @SpringBootTest} needs one to enable component scanning and the Resilience4j
 * auto-configuration. Test-scoped only.
 */
@SpringBootApplication
class PaymentTestApplication {}
