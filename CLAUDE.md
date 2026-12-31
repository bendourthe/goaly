# Goaly

Native Android app (Kotlin, Jetpack Compose, Material 3) for personal goals run as a control loop: reward leading inputs, observe lagging outcomes, adapt through guided rituals.

## Local Check

Run from the repository root in PowerShell before every commit:

```powershell
.\gradlew.bat -q testDebugUnitTest lintDebug assembleDebug
```

Requirements: JDK 17 and Android SDK platform 37. Robolectric tests run at SDK 35 (`app/src/test/resources/robolectric.properties`) because the SDK 36 sandbox needs Java 21.

## Branch Model

- Work branches: `feat/`, `fix/`, `refactor/`, `ci/`, `docs/`, `chore/`, `test/`.
- Work branches merge into `develop`; `develop` merges into `main` at release.

## Rules

- No `INTERNET` permission. Goaly is offline-only.
- Never log user goal content (category names, metric titles, reflections, values).
- Every persisted enum has a stable `id` and a `fromId()` that falls back to a default, so unknown stored values never crash.
- Every class that reads time takes a `java.time.Clock` from `AppContainer`.
- The `domain` package imports no Android or data-layer types; cross-repository writes go through the `TransactionRunner` port.
- All user-facing copy lives in `res/values/strings.xml`, with no exclamation marks and no emoji.
- Design: tonal surfaces with 1dp hairline borders, no shadows or gradients, dynamic color off.

## References

- Domain glossary: [CONTEXT.md](CONTEXT.md)
- Active plan: [docs/releases/v0/v0.1/plans/v0.1.0-goaly-foundation.md](docs/releases/v0/v0.1/plans/v0.1.0-goaly-foundation.md)
- Progress tracker: [docs/todos.md](docs/todos.md)
