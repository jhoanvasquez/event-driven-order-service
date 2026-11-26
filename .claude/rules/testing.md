# Testing rules

Paths: `**/src/test/**`

Test behavior, not implementation. The test pyramid maps to the hexagon.

| Level | What | Tools |
|---|---|---|
| Domain unit | Aggregates, value objects, transitions, invariants — no Spring | JUnit 5, AssertJ, PIT |
| Application | Use cases against in-memory fakes of the ports | JUnit 5 |
| Architecture | Dependency rules, naming, no cycles | ArchUnit |
| Adapter integration | Repositories, outbox, listeners, publisher vs real services | Testcontainers (Postgres, RabbitMQ) |
| Contract | HTTP API + event schemas | OpenAPI / AsyncAPI validation |
| Resilience | Fault injection: latency, 5xx, malformed body | WireMock, Toxiproxy (optional) |
| End-to-end | The named failure scenarios | Testcontainers + harness |

## Rules

- **Domain tests use no mocks and no Spring.** If a domain test needs a mock, the design leaked.
- **Use ports' in-memory fakes** for application tests, not Mockito-heavy setups.
- **Integration tests use Testcontainers**, not shared/local infra. Deterministic and isolated.
- **Every bug fix ships with a regression test** that fails before the fix.
- **Name failure scenarios** in `docs/failure-scenarios.md`; each links to the test that proves it.
- Unit tests → `*Test` (surefire). Integration tests → `*IT` (failsafe, `verify` phase).
- Prefer AssertJ assertions; one behavior per test; arrange–act–assert.
