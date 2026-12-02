package com.hardcore.orders.application.port.out;

import java.util.List;

/** Outbound port over the dead-letter queue: inspect its depth and replay parked messages. */
public interface DeadLetterChannel {

    /** Current number of parked messages. */
    long depth();

    /**
     * Move up to {@code maxMessages} messages from the DLQ back into the main flow, resetting their
     * attempt counter so they get fresh retries. Returns the {@code eventId} of each replayed message.
     */
    List<String> replay(int maxMessages);
}
