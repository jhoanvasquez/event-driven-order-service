# ADR 0001 — Hexagonal architecture as a multi-module Maven build

- Status: Accepted
- Date: 2026-11-26

## Context

The service must keep a clean separation between business logic and infrastructure, and that
separation has to be **enforced**, not just documented. A single-module project relies on
discipline and review to keep Spring, JPA and Jackson out of the core; discipline erodes.

## Decision

Adopt **hexagonal (ports & adapters) architecture**, physically split into a **multi-module Maven
build** so the compiler enforces the direction of dependencies:

```
domain → (nothing)
application → domain
adapters-* → application → domain
bootstrap → everything
architecture-tests → everything (test scope)
```

- `domain`: pure Java 21, zero framework dependencies.
- `application`: use cases (driving ports) and driven ports; depends only on `domain`.
- `adapters-in-*` / `adapters-out-*`: implement the ports; never depend on each other.
- `bootstrap`: the only module that wires everything (Spring Boot composition root).
- `architecture-tests`: **ArchUnit** rules that fail the build on any boundary violation.

The module graph makes an illegal dependency a **compile error**; ArchUnit catches the finer rules
(no adapter→adapter, no framework imports in `domain`, no cycles) that the graph alone can't.

## Consequences

- Positive: boundaries are enforced by tooling; the domain stays testable without Spring; adapters
  are swappable; the structure screams the architecture.
- Negative: more modules and POM ceremony; persistence needs separate models + mappers (see the
  JPA-vs-records note). Accepted as the cost of enforced boundaries.

## When we'd change our mind

If the service stayed trivially small and the module ceremony clearly outweighed the benefit, a
single module with ArchUnit package rules would be enough. For a system with messaging, outbox,
and resilience, the enforced split pays for itself.
