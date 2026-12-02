package com.hardcore.orders.application.service;

import com.hardcore.orders.application.port.in.ReplayDeadLetters;
import com.hardcore.orders.application.port.out.DeadLetterChannel;
import com.hardcore.orders.application.port.out.ReplayAudit;
import java.time.Clock;
import java.util.List;
import java.util.Objects;

/**
 * Replays parked messages from the DLQ back into the main flow and records each in the audit trail.
 * Idempotent consumers (the inbox) make replay safe to run more than once.
 */
public final class ReplayDeadLettersService implements ReplayDeadLetters {

    private final DeadLetterChannel deadLetters;
    private final ReplayAudit audit;
    private final Clock clock;

    public ReplayDeadLettersService(DeadLetterChannel deadLetters, ReplayAudit audit, Clock clock) {
        this.deadLetters = Objects.requireNonNull(deadLetters);
        this.audit = Objects.requireNonNull(audit);
        this.clock = Objects.requireNonNull(clock);
    }

    @Override
    public int replay(int maxMessages) {
        if (maxMessages <= 0) {
            throw new IllegalArgumentException("maxMessages must be > 0, was " + maxMessages);
        }
        List<String> replayed = deadLetters.replay(maxMessages);
        replayed.forEach(eventId -> audit.recordReplay(eventId, clock.instant()));
        return replayed.size();
    }
}
