-- Transactional outbox (events committed with the order) and inbox (idempotent consumers).

create table outbox_events (
    event_id       uuid          primary key,
    event_type     varchar(100)  not null,
    aggregate_type varchar(50)   not null,
    aggregate_id   varchar(100)  not null,
    correlation_id uuid          not null,
    causation_id   uuid,
    schema_version integer       not null,
    payload        text          not null,
    occurred_at    timestamptz   not null,
    status         varchar(16)   not null default 'PENDING',
    sent_at        timestamptz,
    version        bigint        not null
);

-- The relay scans pending events oldest-first.
create index idx_outbox_pending on outbox_events (status, occurred_at);

create table inbox_events (
    event_id    uuid        primary key,
    event_type  varchar(100) not null,
    received_at timestamptz  not null,
    version     bigint       not null
);
