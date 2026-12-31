# 0004 Frozen Closed Weeks

**Status:** Accepted
**Date:** 2026-12-30
**Decided by:** project owner, at v0.1.0 plan approval

## Context

Users edit, archive, and retarget goals often. If past weeks were rescored from current settings, raising a target today would silently turn last month's kept weeks into misses and break the streak.

## Decision

- When a week closes, `CloseWeeks` scores it once with the applicability rule and stores the status in `weeks.closed_status` with `closed_at`.
- A stored status is never recomputed. `storeClosedStatus` refuses to overwrite, and `setMode` refuses to change a closed week.
- The walk is idempotent and resumes from the last stored week after a crash. One run stores at most 520 weeks.
- Week start locks once any activity log or closed week exists, so stored week keys always match the active week start.

## Consequences

- Past results are stable and explainable; only the open week reacts to edits.
- A scoring rule change in a later version applies to new weeks only, unless a migration deliberately rescores.
- Changing week start after history exists needs a future migration that re-keys stored weeks; v0.1 blocks it instead.
