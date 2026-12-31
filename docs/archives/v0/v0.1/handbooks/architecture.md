# Architecture Overview

Goaly is a single-module native Android app (`app/`, package `com.bendourthe.goaly`) written in Kotlin with Jetpack Compose and Material 3. It is offline-first: all data lives on the device in Room and a Preferences DataStore.

## Layers

The code follows Clean Architecture with MVVM. Dependencies point inward, toward `domain`.

| Layer | Package | Holds | Depends on |
|-------|---------|-------|------------|
| Domain | `domain/` | Models, repository interfaces, time and schedule rules, scoring, XP rules, use cases | Kotlin and `java.time` only |
| Data | `data/` | Room database and DAOs, repository implementations, DataStore settings, JSON blueprint codec and import/export | Domain |
| UI | `ui/` | Compose screens, view models, theme, navigation | Domain |

Domain sub-packages:

- `domain/model`: entities and enums. Every stored enum implements `StableId` and is read with `stableFromId`, so an unknown stored value falls back to a safe default instead of crashing.
- `domain/repository`: repository interfaces plus the `TransactionRunner` port, which lets a use case run several writes in one transaction without knowing about Room.
- `domain/time`: `WeekCalendar` (today, current week, week of a day for a given week start) and `PeriodWindow` (an inclusive range of epoch days).
- `domain/schedule`: `ScheduleResolver`, which finds which schedule slots fall on a day.
- `domain/scoring`: `PeriodScorer`, `StreakCalculator`, and `DialModel`. See [Scoring](scoring.md).
- `domain/xp`: `XpRules`.
- `domain/usecase`: `CloseWeeks`, `QuickLog`, `ObserveDialState`, `ImportFile`, `BuildDailyPulse`, `CompleteDailyPulse`.

## Dependency Injection

Injection is manual (no Hilt or Koin). See [ADR 0001](../../../../decisions/0001-manual-dependency-injection.md).

- `AppGraph` (interface) lists every repository and use case the UI needs.
- `AppContainer` implements it with `by lazy` singletons and is created once in `GoalyApplication.onCreate`.
- `ui/GoalyViewModels.kt` holds the single `ViewModelProvider.Factory`, with one `initializer { }` block per view model.
- Tests build `TestAppGraph` (in `app/src/test/.../fakes/UiTestSupport.kt`) over an in-memory Room database, so view-model and screen tests run against real DAOs.

## Navigation

`ui/navigation/Routes.kt` defines type-safe `@Serializable` routes for navigation-compose.

- Four tabs: Dial (`DialRoute`), Rituals, Progress, Goals. The `TopLevelTab` enum pairs each route with its label and filled and outlined icons.
- A tab switch pops back to `DialRoute` with `saveState = true` and restores the target tab's state, so Back from any tab returns to the Dial and a second Back leaves the app.
- Tabs cross-fade; pushed screens (editors, Settings, Archived, Daily Pulse) slide in. Both follow `LocalReduceMotion`.
- `GoalyApp` waits for the first settings value, then starts on `OnboardingRoute` or `DialRoute` depending on `onboardingComplete`.

## Incoming Files

`MainActivity` accepts `ACTION_SEND` and `ACTION_VIEW` for `application/json`, `application/octet-stream`, and `text/plain`. It reads the file into memory right away (the sender's URI grant is temporary, and the read is capped at 6 MB) and hands it to `IncomingFiles`. The UI then asks the user to open or dismiss it. Nothing is imported without that confirmation.

## Transactions and Failure Handling

- Multi-row writes (the Daily Pulse, blueprint import, backup restore) run in one Room transaction through `TransactionRunner` or `withTransaction`, so a failure leaves earlier data untouched.
- Repository writes return `Result`. Use cases convert a failed write into `WriteFailure`, and the UI shows a calm message with a retry where retrying makes sense.
- DataStore cannot join a Room transaction, so a backup restore writes settings only after the database transaction commits and reports a settings failure separately.

## Build and Toolchain

| Item | Value |
|------|-------|
| Kotlin | 2.4.10 (AGP built-in Kotlin) |
| Android Gradle Plugin | 9.5.1, Gradle 9.9.0, JDK 17 |
| SDK levels | compileSdk 37, targetSdk 36, minSdk 28 |
| Compose | BOM 2026.09.00, Material 3 |
| Storage | Room 2.8.5 (KSP 2.3.13, schema exported to `app/schemas/`), Preferences DataStore 1.3.0 |
| Other | kotlinx.serialization 1.12.0, navigation-compose 2.10.2, `sh.calvin.reorderable` 3.1.0 |
| Tests | JUnit 4, Robolectric 4.17 (SDK 35, runtime pinned through the `robolectricRuntime` configuration), Turbine, JaCoCo |

Versions live in `gradle/libs.versions.toml`.

## Verification Commands

Run from the repository root:

```powershell
.\gradlew.bat -q testDebugUnitTest lintDebug assembleDebug
.\gradlew.bat -q jacocoTestReport
```

The first command is the local gate (unit tests, lint, debug APK). The second writes the coverage report to `app/build/reports/jacoco/`.
