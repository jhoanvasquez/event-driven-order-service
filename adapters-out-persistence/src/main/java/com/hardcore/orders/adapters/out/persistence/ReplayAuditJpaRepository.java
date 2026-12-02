package com.hardcore.orders.adapters.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

/** Spring Data repository over the replay audit trail. Internal to the persistence adapter. */
interface ReplayAuditJpaRepository extends JpaRepository<ReplayAuditEntity, Long> {}
