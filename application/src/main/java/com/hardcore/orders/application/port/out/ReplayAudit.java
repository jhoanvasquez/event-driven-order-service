package com.hardcore.orders.application.port.out;

import java.time.Instant;

/** Outbound port for the append-only audit trail of DLQ replays. */
public interface ReplayAudit {

    void recordReplay(String eventId, Instant replayedAt);
}
