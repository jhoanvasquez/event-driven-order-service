package com.hardcore.orders.adapters.in.messaging;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Configuration for the delayed retry tiers. Each tier is a queue with a queue-level TTL; the number
 * of tiers is the maximum number of retries before a message is dead-lettered. Defaults to 5s / 30s
 * / 5m.
 */
@Component
class RetryTiers {

    private final long[] delaysMs;

    RetryTiers(
            @Value("${order-service.payment-retry.delays-ms:5000,30000,300000}") long[] delaysMs) {
        if (delaysMs.length == 0) {
            throw new IllegalArgumentException("at least one retry tier is required");
        }
        this.delaysMs = delaysMs.clone();
    }

    int count() {
        return delaysMs.length;
    }

    /** The maximum number of retries before dead-lettering (one per tier). */
    int maxAttempts() {
        return delaysMs.length;
    }

    long delayMs(int tierIndex) {
        return delaysMs[tierIndex];
    }
}
