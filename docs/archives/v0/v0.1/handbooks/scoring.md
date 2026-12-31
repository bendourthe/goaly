# Scoring

Goaly judges inputs, not outcomes. Only leading-input counter habits and scheduled activities are scored; lagging telemetry, numeric trackers, milestones, and micro logs are never scored and never earn XP. All scoring code is pure Kotlin in `domain/scoring/` and `domain/xp/`, covered by JVM unit tests. See [ADR 0003](../../../../decisions/0003-target-floor-scoring-rules.md).

## Weeks

- A week starts on Monday or Sunday (the `weekStart` setting) and is computed by `WeekCalendar`.
- Logs are grouped by their stored `local_day`, so the week a log belongs to never changes after it is written.
- The open week is the current one. Every earlier week is closed.

## Applicability

A metric counts toward a week only when all three hold (`PeriodScorer.isApplicable`):

- It was created on or before the week's last day.
- It was not archived before the week's first day.
- Its category was not archived before the week's first day.

So a metric archived on Wednesday still counts for that whole week, both while the week is open and after it closes.

## Metric Status

`PeriodScorer.scoreMetric` gives each applicable metric one status for the week.

| Cadence | Target | Floor | Progress |
|---------|--------|-------|----------|
| `WEEKLY` | `targetCount` | `floorCount`, or the target when absent | Sum of log counts in the week |
| `DAILY` | `targetCount` x 7 | `floorCount` x 7 | Each day's count is capped at `targetCount` before summing |
| Other cadences | Not scored in v0.1 (status `NOT_SCORED`) | | |

Two progress numbers are kept:

- **Target progress** sums `COMPLETED` logs only.
- **Floor progress** sums `COMPLETED` and `FLOOR_VERSION` logs. A minimum version of a session helps the floor, never the target.

The status is the first rule that matches:

1. Target progress reaches the target: `TARGET_MET`.
2. Floor progress reaches the floor: `FLOOR_MET`.
3. The week is open: `IN_PROGRESS`.
4. Otherwise: `MISSED`.

## Category and Week Status

The same combining rule is applied to a category (over its metrics) and to the week (over its categories), ignoring `NOT_SCORED` entries:

| Condition | Category status | Week status |
|-----------|-----------------|-------------|
| Nothing scored | `NOT_SCORED` | `EMPTY` |
| All met their target | `TARGET_MET` | `TARGET` |
| All met at least their floor | `FLOOR_MET` | `FLOOR_SHIELD` |
| Some below floor, week open | `IN_PROGRESS` | `IN_PROGRESS` |
| Some below floor, week closed | `MISSED` | `MISSED` |

## Floor Mode

Each week has a mode, Target or Floor, set with the Target / Floor switch on the Dial (Floor wraps the dial in the shield ring). Floor Mode changes only what the dial shows: the visible progress and goal switch from target numbers to floor numbers. Statuses are computed the same way in both modes, so turning Floor Mode on can never downgrade a week that met its targets.

## Closing Weeks

`CloseWeeks` runs whenever the Dial state is observed. It walks forward from the week after the last stored one (or from the week of the first category), scores each closed week once, and stores the result in `weeks.closed_status`. A stored status is never recomputed, so editing a goal today cannot rewrite last month. One run walks at most 520 weeks; a longer gap finishes on the next run. See [ADR 0004](../../../../decisions/0004-frozen-closed-weeks.md).

## Streak

`StreakCalculator.currentStreak` counts consecutive kept weeks back from last week:

- `TARGET` and `FLOOR_SHIELD` keep the streak. Meeting the floor preserves the streak in full.
- `MISSED`, `EMPTY`, an unknown stored status, or a missing row ends it.
- **Grace week:** the week the first category was created counts if it qualifies and is skipped if not, so starting mid-week is never a penalty.
- The open week adds 1 as soon as it qualifies.

## Dial

`DialModel.segments` builds one segment per active category in sort order. A segment's fill is the mean, over its scored metrics, of visible progress divided by goal, each capped at 1. In Target mode a tick marks the floor position when the floor is below the target. The headline percentage and the week status come from all applicable metrics, including ones archived during the open week, so the open week shows what will be frozen when it closes.

## XP

XP rewards inputs and rituals only (`XpRules`). It is frozen on the row when written.

| Event | XP |
|-------|----|
| Scheduled activity completed | 40 |
| Counter habit rep | 25 per unit of count |
| Floor version (minimum) of either | 20 |
| Daily Pulse completed | 15, once per day |

Undoing a quick log deletes its row and therefore its XP. Re-finishing the Daily Pulse rewrites only the Pulse logs of the items it asks about again. The once-per-day ritual row keeps the Pulse bonus from being paid twice.
