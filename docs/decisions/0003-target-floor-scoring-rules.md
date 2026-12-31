# 0003 Target and Floor Scoring Rules

**Status:** Accepted
**Date:** 2026-12-30
**Decided by:** project owner, at v0.1.0 plan approval

## Context

The product rewards leading inputs and offers a Floor Mode Shield so a hard week does not break the streak. The rules must be predictable, testable without a device, and must never punish the user for turning Floor Mode on.

## Decision

- Only leading-input `COUNTER_HABIT` and `SCHEDULED_ACTIVITY` metrics with `WEEKLY` or `DAILY` cadence are scored in v0.1. Other cadences are not scored until their rituals exist.
- `DAILY` targets become target x 7 per week, with each day's count capped at the daily target.
- A missing floor equals the target.
- `FLOOR_VERSION` logs count toward the floor only; `COMPLETED` logs count toward both.
- A metric applies to a week when it was created on or before the week's end and neither it nor its category was archived before the week's start.
- Floor Mode changes only the visible goal. Statuses are the same in both modes.
- A category or week is `TARGET` when all scored parts met their target, `FLOOR_SHIELD` when all met at least their floor, otherwise `IN_PROGRESS` (open) or `MISSED` (closed).
- The streak counts `TARGET` and `FLOOR_SHIELD` weeks. The week of the first category is a grace week, and an `EMPTY` week ends the streak.
- XP: 40 per scheduled activity, 25 per counter rep, 20 per floor version, 15 per Daily Pulse (once a day). XP is frozen on the row.

The full rules are in [`docs/handbooks/scoring.md`](../handbooks/scoring.md).

## Consequences

- All rules live in pure Kotlin (`PeriodScorer`, `StreakCalculator`, `XpRules`) with JVM tests.
- Meeting the floor keeps the streak, so the all-or-nothing drop-off is gone.
- Biweekly, monthly, and quarterly cadences show as "not scored" until v0.2 defines their periods.
