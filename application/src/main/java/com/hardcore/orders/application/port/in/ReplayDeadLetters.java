package com.hardcore.orders.application.port.in;

/**
 * Inbound (driving) port: replay parked messages from the DLQ back into the main flow. Used by the
 * operator (admin endpoint) to recover messages once the underlying cause is fixed. Safe because
 * consumers are idempotent.
 */
public interface ReplayDeadLetters {

    /**
     * Replay up to {@code maxMessages} dead letters, resetting their retry attempt counter. Returns
     * how many were replayed (fewer if the DLQ held fewer).
     */
    int replay(int maxMessages);
}
