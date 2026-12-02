-- Append-only audit trail of DLQ replays.
create table dlq_replay_audit (
    id          bigint generated always as identity primary key,
    event_id    varchar(100) not null,
    replayed_at timestamptz  not null
);

create index idx_replay_audit_event_id on dlq_replay_audit (event_id);
