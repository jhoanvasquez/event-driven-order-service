# Domain rules

Paths: `domain/**`

The domain is the core. It must read like a model of the business, not of the framework.

## Hard rules (enforced by ArchUnit)

- **Zero framework imports.** No `org.springframework.*`, no `jakarta.persistence.*`, no
  `com.fasterxml.jackson.*`. Only the JDK and test libraries.
- **Points at nothing outward.** No imports from `application` or `adapters`.
- **No JPA.** The domain is never a persistence model. Classes carrying `@Entity`/`@Table`
  live in `adapters-out-persistence`.

## Modeling

- **Ubiquitous language.** Class and method names match `docs/domain-glossary.md`.
- **Aggregates enforce invariants.** `Order` (root) owns its lines; illegal states cannot be
  constructed. Reference other aggregates by id, never by object. One aggregate per transaction.
- **Value objects are records** with validation in the compact constructor: `OrderId`, `Money`,
  `Sku`, `Quantity`, `CorrelationId`. Self-validating, immutable.
- **Records are shallowly immutable.** Copy collections with `List.copyOf(...)` in the compact
  constructor. Beware arrays and mutable members.
- **Domain events are records**, past tense, immutable, no framework types. Raised by the
  aggregate, collected, handed to the outbox by the application layer.
- **Model expected outcomes as sealed types**, not exceptions: e.g.
  `PaymentResult = Approved | Declined | RetryableFailure`. Use pattern-matching `switch` so the
  compiler forces every case.
- **Aggregates are classes, not records** — they have lifecycle state. Either mutate under
  guarded transitions, or return a new instance per transition. Pick one and be consistent.
- **Domain services only** for rules that fit no single aggregate (e.g. pricing policy).

## Testing

- Pure unit tests (JUnit 5 + AssertJ), **no mocks, no Spring**.
- Mutation testing (PIT) runs on this module; aim for a high mutation score.
