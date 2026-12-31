# Changelog

All notable changes to this project are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

## [0.1.0] - 2026-12-30

### Added

- Project governance baseline: README, CHANGELOG, DEVLOG, docs tree, and the `v0.1.0` implementation plan.
- Android app scaffold: Kotlin 2.4, Jetpack Compose with Material 3, minSdk 28, targetSdk 36, manual dependency injection.
- Room database (nine tables, exported schema) and Preferences DataStore settings.
- Light and Dark design system with Space Grotesk and JetBrains Mono, eight category accents, motion that respects reduced animations, and named haptics.
- Onboarding with three paths: build step by step, start from one of three templates, or import a Goaly file.
- Dial home screen: N-segment weekly dial, streak with a grace week, Target / Floor Mode Shield switch, and one-tap quick logs with Undo.
- Goals tab: add, edit, reorder, and archive categories and metrics; Archived list with restore and delete; Settings for theme, haptics, and week start.
- JSON blueprint and backup export, blueprint import, and confirmed backup restore with a preview of what will be restored; share-sheet and "open with" import.
- Daily Pulse ritual: three-card wizard for today's sessions, habit wins, and a short reflection, with XP awarded once per day.
- Rituals and Progress tabs with calm placeholders for the v0.2.0 to v0.4.0 features.
- Handbook topics (architecture, data model, design system, scoring) and ADRs 0001 to 0004.

Known follow-ups (20 at release, each with an owner and next step) are in `docs/releases/v0/v0.1/known-gaps.md`. This release changes no opt-in capability beyond the in-app Settings switches (theme, haptics, week start).
