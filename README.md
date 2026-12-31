# Goaly

Goaly is a native Android app for personal goals that works as a control loop: you judge the inputs you control, debug the outcomes you do not, and adapt your plan through short guided reviews instead of pass/fail resolutions.

## Status

Pre-release. Version `v0.1.0` is implemented: onboarding, the Dial, Goals management, JSON backup and blueprints, and the Daily Pulse ritual. See the plan in [docs/releases/v0/v0.1/plans/](docs/releases/v0/v0.1/plans/) and the handbook in [docs/handbooks/](docs/handbooks/README.md).

## Core Ideas

- **Leading inputs:** XP, streaks, and grades reward actions under your control, never lagging outcomes.
- **Target Mode and Floor Mode:** every goal has a standard week and an optional minimum week; meeting the floor keeps the streak.
- **Guided rituals:** daily, weekly, monthly, and quarterly reviews run as short card wizards built from your active goals.
- **User-defined categories:** categories, metrics, schedules, and cadences are all configurable.

## Tech Stack

- Kotlin, Jetpack Compose, Material 3
- Room (offline-first storage) and Jetpack DataStore (preferences)
- Clean Architecture with MVVM (`data`, `domain`, `ui`)

## Build and Run

Prerequisites: JDK 17 and the Android SDK (platform 36). From the repository root in PowerShell:

```powershell
.\gradlew.bat assembleDebug
.\gradlew.bat testDebugUnitTest
```

The debug APK is written to `app\build\outputs\apk\debug\app-debug.apk`. Install it with `adb install -r app\build\outputs\apk\debug\app-debug.apk`. A release build is unsigned unless a local `keystore.properties` (gitignored) provides `storeFile`, `storePassword`, `keyAlias`, and `keyPassword`.

## Repository Layout

- `app/`: the Android application module
- `docs/releases/`: per-version plans and comparison reports
- `docs/handbooks/`: living technical documentation
- `docs/decisions/`: architecture decision records
- `docs/todos.md`: project progress tracker
- `docs/DEVLOG.md`: release index

## Branching

`feat/*`, `fix/*`, `refactor/*`, `docs/*`, `chore/*`, `test/*`, and `ci/*` branches merge into `develop`; `develop` merges into `main` at release time.
