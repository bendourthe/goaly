# Data Model

Goaly stores goals and history in one Room database (`GoalyDatabase`, schema version 1, nine tables) and user preferences in one Preferences DataStore. The schema is category-agnostic: no life area is hard-coded. The exported schema is committed at `app/schemas/com.bendourthe.goaly.data.db.GoalyDatabase/1.json`.

## Tables

| Table | One row is | Key columns | Deleting the parent |
|-------|-----------|-------------|---------------------|
| `goal_categories` | A user category (for example "Movement") | name, description, icon key, accent key, sort order, archived flag and time, created time | n/a |
| `goal_metrics` | A goal inside a category | type, role, cadence, target and floor counts, numeric target fields, milestone fields, Health Connect fields (unused until v0.3), active flag, archived time | Category deleted: metrics deleted (cascade) |
| `schedule_slots` | A weekly time slot of a scheduled activity | day of week, start minute, duration, location, flex swap days | Metric deleted: slots deleted |
| `milestone_tasks` | A checklist item of a milestone project | title, done flag and time, sort order | Metric deleted: tasks deleted |
| `activity_logs` | One logged input | metric, optional slot, occurred time, local day, count, kind, source, external id, XP awarded | Metric deleted: logs deleted. Slot deleted: link set to null |
| `numeric_readings` | One numeric value (v0.2 and later) | metric, value, recorded time, local day | Metric deleted: readings deleted |
| `micro_logs` | A three-field reflection | optional metric and category, context, measure, adjustment | Links set to null |
| `ritual_sessions` | One ritual run per period | type, period key, started and completed time, XP | n/a |
| `weeks` | Per-week state | week start day, Target or Floor mode, frozen closed status | n/a |

## Rules Built Into the Schema

- **Local day:** every log stores `local_day` (epoch day in the device zone at write time). Scoring groups by this column, so a time-zone change never moves an old log into another week.
- **Count and kind:** an activity log has a `count` (normally 1) and a `kind`: `COMPLETED` or `FLOOR_VERSION`. Floor versions count toward the floor only. See [Scoring](scoring.md).
- **Frozen XP:** `xp_awarded` is written with the log and never recomputed, so a future rule change does not rewrite past XP. Total XP is the sum of `xp_awarded` over `activity_logs` plus `ritual_sessions`.
- **No duplicate imports:** `(source, external_id)` is unique on `activity_logs`, ready for Health Connect sync in v0.3.
- **One ritual per period:** `(type, period_key)` is unique on `ritual_sessions`. Completing a ritual inserts with "ignore" and then updates the completion time, because minSdk 28 ships SQLite 3.22, which has no UPSERT. The XP is therefore awarded once per period.
- **Archive, never lose history:** archiving sets `archived_at` and keeps every log. Archived metrics and categories still count for the weeks they were active in.

## Validation

`MetricRules.validate` is the single per-type rule set, used by the editors, the importer, and the scorer:

- Titles must not be blank and must be at most 80 characters.
- Counter and scheduled metrics need a target from 1 to 99 (`MAX_COUNT`); a floor must be from 1 to the target.
- A numeric tracker needs a direction; a `RANGE` direction needs ordered bounds.
- Slots start between 00:00 and 23:59 and last 5 to 720 minutes.

A stored row that breaks a rule still loads; the scorer treats it as not scored.

## Settings

`DataStoreSettingsRepository` stores four keys: theme mode, onboarding complete, week start, and haptics enabled. A corrupt file is replaced with defaults.

- Week start defaults to the device locale's first day (Sunday or Monday) until the user picks one. Finishing onboarding saves the effective value, so a later locale change cannot move week boundaries.
- Week start locks once history exists (an activity log or a closed week), because stored week rows are keyed by their start day. A backup restore may still set it.

## Blueprint and Backup Files

One JSON format covers both file kinds. `BlueprintCodec` reads and writes it with kotlinx.serialization.

| Field | Meaning |
|-------|---------|
| `format` | `goaly.blueprint` (goals only, to share) or `goaly.backup` (everything) |
| `schemaVersion` | Version that wrote the file (1) |
| `minReaderVersion` | Oldest reader that can read it; a newer value is refused with a clear message |
| `settings` | Backup only: theme, haptics, week start |
| `categories[].metrics[].slots[]` and `tasks[]` | The goal structure, linked by string keys (`c12`, `m40`, `s7`) that are remapped to new ids on import |
| `history` | Backup only: activity logs, readings, micro logs, ritual sessions, weeks |

Import safety:

- Files over 5 MB are refused while being read.
- Unknown metric types, roles, cadences, and directions skip that metric and appear in the import report.
- Unknown icons and accents fall back to defaults.
- A blueprint import adds at most 50 categories with at most 50 metrics each, trims names to the editor limits, and drops blank checklist items.
- A blueprint import is additive. A backup restore replaces everything in one transaction, after a confirmation that shows what will be restored and how many unreadable entries will be left out.
- Restored logs with an unknown kind, a count outside 1 to 99, an unreadable date, or a missing metric are skipped and reported. Restored XP is capped at what one log can earn, and a log can attach only to a slot of its own metric.

Three starter templates ship in `app/src/main/assets/blueprints/` in the same format.
