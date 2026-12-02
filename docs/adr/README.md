# Architecture Decision Records

Each non-obvious decision is recorded here: context, decision, consequences, and when we'd change
our mind.

| ADR | Decision |
|---|---|
| [0001](0001-hexagonal-multi-module.md) | Hexagonal architecture as a multi-module Maven build |
| [0002](0002-rabbitmq-vs-kafka.md) | RabbitMQ as the broker (vs Kafka) |
| [0003](0003-transactional-outbox.md) | Transactional outbox, and where domain→integration mapping happens |
| [0004](0004-message-retry-tiers.md) | Message-level retry tiers, attempt counter, and the open-circuit rule |
| [0005](0005-virtual-threads.md) | Virtual threads: evaluate, don't assume |
