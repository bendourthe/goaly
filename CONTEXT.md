# Goaly Domain Glossary

Shared language for code, docs, and copy. Each term lists its definition, words to avoid, and its relationships.

## Category

- **Definition:** A user-named area of life (for example "Movement") that groups metrics and owns one accent color and icon.
- **Avoid:** pillar, area, goal (a category is not itself a goal).
- **Relationships:** Has many Metrics. Archiving a Category removes it from the Dial without deleting history. One Dial segment per active Category.

## Metric

- **Definition:** One measurable thing inside a Category, with a role, a type, and a cadence.
- **Avoid:** habit (a habit is one metric type), task.
- **Relationships:** Belongs to one Category. Has Activity Logs, Numeric Readings, Schedule Slots, or Milestone Tasks depending on its type.

## Leading Input

- **Definition:** A Metric role for actions the user controls (sessions done, reps completed). Only Leading Inputs earn XP and count toward Week Status.
- **Avoid:** habit metric, action item.
- **Relationships:** Opposite of Lagging Telemetry. Scored by the weekly scorer when its type is a counter habit or scheduled activity.

## Lagging Telemetry

- **Definition:** A Metric role for outcomes the user observes but does not directly control (resting heart rate, a weekly rating).
- **Avoid:** result, KPI, outcome goal.
- **Relationships:** Never scored and never rewarded. Shown for context and reviewed in later rituals.

## Target

- **Definition:** The standard amount of a Leading Input for one week (for example 3 sessions).
- **Avoid:** goal, quota.
- **Relationships:** Paired with a Floor. Meeting every Target in a week makes the Week Status `TARGET`.

## Floor

- **Definition:** The minimum amount of a Leading Input that still counts as a kept week. A Metric without a Floor uses its Target as its Floor.
- **Avoid:** fallback, minimum goal.
- **Relationships:** At most the Target. Minimum-version logs count toward the Floor only.

## Floor Mode Shield

- **Definition:** A per-week switch that makes the Dial show Floor goals for a hard week; a week where every Category meets its Floor keeps the Streak as a Floor Shield week.
- **Avoid:** easy mode, cheat week, skip.
- **Relationships:** Stored per week. Never downgrades a week that met its Targets. Closed weeks cannot change mode.

## Week Status

- **Definition:** The result of one week across scored Categories: `TARGET`, `FLOOR_SHIELD`, `IN_PROGRESS`, `MISSED`, or `EMPTY`.
- **Avoid:** grade (grades arrive in v0.2), score.
- **Relationships:** Computed live for the open week; stored once for a Closed Week. Drives the Streak.

## Closed Week

- **Definition:** A week whose last day has passed. Its Week Status is computed once, stored, and never recomputed.
- **Avoid:** past week (ambiguous about whether it is stored).
- **Relationships:** Later edits to Targets, Floors, or archive state change only the open week, never a Closed Week.

## Streak

- **Definition:** The number of consecutive `TARGET` or `FLOOR_SHIELD` weeks counting back from the most recent Closed Week, plus the current week once it qualifies.
- **Avoid:** chain, combo.
- **Relationships:** Read from stored Closed Week statuses. Starts with a Grace Week. Ended by a `MISSED` or `EMPTY` week.

## Grace Week

- **Definition:** The week in which the user created their first Category. It counts toward the Streak if it qualifies and is skipped if it does not.
- **Avoid:** trial week.
- **Relationships:** Prevents a partial first week from starting every Streak at zero.

## Ritual

- **Definition:** A short guided card flow that reviews or records the user's inputs for one period (day, week, month, or quarter).
- **Avoid:** review form, survey, check-in screen.
- **Relationships:** Each completed Ritual is one Ritual Session per period. Daily Pulse is the first Ritual.

## Daily Pulse

- **Definition:** The daily Ritual: confirm today's scheduled activities, mark habit wins, and optionally write a three-field reflection.
- **Avoid:** daily check-in, journal.
- **Relationships:** Writes Activity Logs and one Ritual Session per day. Awards +15 XP once per day.

## Quick Log

- **Definition:** A one-tap log of a due Leading Input from the Dial.
- **Avoid:** check off, tick.
- **Relationships:** Writes one Activity Log that can be undone. Uses Slot Occurrences to decide what is due today.

## Slot Occurrence

- **Definition:** One dated instance of a Schedule Slot in a given week (for example "Strength, Monday 07:00 this week").
- **Avoid:** event, appointment.
- **Relationships:** Produced by the schedule resolver from Schedule Slots. Decides due items for Quick Log and Daily Pulse.

## Blueprint

- **Definition:** A JSON file describing Categories, Metrics, Slots, and Milestone Tasks without history, used for starter templates and sharing.
- **Avoid:** preset, config.
- **Relationships:** Imported additively. Starter templates are bundled Blueprints.

## Backup

- **Definition:** A JSON file holding the full structure plus history and selected settings.
- **Avoid:** export (export can produce either a Blueprint or a Backup).
- **Relationships:** Restoring a Backup replaces all data after confirmation.

## XP

- **Definition:** Experience points earned only for Leading Inputs and Ritual completions, frozen on each log when it is written.
- **Avoid:** points, score.
- **Relationships:** Undoing a log removes its XP. Levels arrive in v0.2.
