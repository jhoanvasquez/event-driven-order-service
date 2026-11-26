# Git & PRs

Always loaded.

- **Conventional commits.** `feat:`, `fix:`, `refactor:`, `test:`, `docs:`, `chore:`, `ci:`.
  Imperative, scoped (`feat(domain): ...`), no AI attribution.
- **Small PRs.** One vertical slice per PR. If a change exceeds ~400 lines, split it into
  chained PRs.
- **An ADR for every non-obvious decision.** New framework, datastore, broker topology change,
  retry/resilience design, or a Java-feature trade-off (e.g. virtual threads) → add
  `docs/adr/NNNN-<slug>.md` (context, decision, consequences, when you'd change your mind).
- **CI must be green before merge:** `./mvnw verify` — compile, unit tests, ArchUnit, and the
  integration tests. An ArchUnit violation blocks the merge; do not relax the rule to pass.
- **No secrets** in any commit, ever. Config via env vars; `env.example` holds placeholders only.
