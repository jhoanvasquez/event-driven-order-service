package com.hardcore.orders.adapters.out.persistence;

import com.hardcore.orders.application.port.out.ReplayAudit;
import java.time.Instant;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Persistence adapter for the {@link ReplayAudit} port. */
@Repository
class ReplayAuditAdapter implements ReplayAudit {

    private final ReplayAuditJpaRepository repository;

    ReplayAuditAdapter(ReplayAuditJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional
    public void recordReplay(String eventId, Instant replayedAt) {
        repository.save(new ReplayAuditEntity(eventId, replayedAt));
    }
}
