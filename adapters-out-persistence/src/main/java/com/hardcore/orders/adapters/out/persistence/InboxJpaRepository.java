package com.hardcore.orders.adapters.out.persistence;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Spring Data repository over the inbox. Internal to the persistence adapter. */
interface InboxJpaRepository extends JpaRepository<InboxEventEntity, UUID> {}
