# 0001 Manual Dependency Injection

**Status:** Accepted
**Date:** 2026-12-30
**Decided by:** project owner, at v0.1.0 plan approval

## Context

The spec suggested Hilt, or the DI framework used by the reference projects. MileStone uses a hand-written `AppContainer`; lumifold uses no DI at all (`object` singletons). Goaly v0.1.0 has one module, about a dozen repositories and use cases, and no background workers yet.

## Decision

Use manual dependency injection:

- `AppGraph` is an interface listing what the UI needs.
- `AppContainer` implements it with `by lazy` singletons and is created in `GoalyApplication`.
- One `ViewModelProvider.Factory` in `ui/GoalyViewModels.kt` builds every view model.
- Tests supply `TestAppGraph` over an in-memory database.

## Consequences

- No annotation processing for DI, faster builds, and no generated code to debug.
- Wiring is explicit and readable in two files.
- Adding a view model means adding one `initializer { }` line.
- WorkManager workers (v0.3) will need a small custom `WorkerFactory` reading from `AppContainer`. If the graph grows past what two files can hold clearly, revisit Hilt in a new ADR that supersedes this one.
