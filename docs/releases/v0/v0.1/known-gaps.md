# Known Gaps -- v0.1

**Status**: in-progress
**Last updated**: 2026-12-30

Tags: `[NI]` not implemented, `[DF]` deferred, `[BG]` bug, `[MT]` missing test, `[WN]` warning, `[QG]` quality gate.

## v0.1.0

**Summary**: 3 open (1 WN, 1 QG, 1 MT), 2 closed (MT-1, WN-2).

### Open

- **[WN-1] Lint warnings accepted in Phase 1**
  - Source phase: Phase 1
  - Plan reference: T001, T003
  - Reason: 12 lint warnings remain by design: `GradleDependency` (5) and `NewerVersionAvailable` (4) and `AndroidGradlePluginVersion` (1) flag the version set pinned to match MileStone; `OldTargetApi` (1) flags targetSdk 36, chosen in the plan; `UnusedAttribute` (1) flags `enableOnBackInvokedCallback`, which is ignored below API 33 as intended.
  - Suggested next step: revisit the version set in a dedicated dependency-upgrade plan after v0.1.0; keep 0 lint errors as the gate.

- **[QG-1] Implementation status report tool unavailable**
  - Source phase: Phase 1
  - Plan reference: run start (implement-phase progress reporting)
  - Reason: `status_snapshot.py` refused to build a snapshot for this run: each attempt required another internal field (`started_at`, then a continuation id), so the standard status report could not be rendered. Plain status notes are used instead.
  - Suggested next step: check the snapshot tool's overlay schema against `references/status-snapshot.json` in the Nexus-Hub skill and fix whichever is out of date; retry at the next phase boundary.

- **[MT-2] No Robolectric Compose test for the quick-log chip tap**
  - Source phase: Phase 8
  - Plan reference: T035 (planned `DialScreenTest`, cut-line item 2)
  - Reason: under Robolectric the chip tap never reached the `combinedClickable` (no haptic call, no stored log), even after scrolling it into view; three iterations did not resolve it. Quick log, undo, the double-tap guard, and the Floor toggle are covered by `DialViewModelTest`, and the chip tap, snackbar, Undo, and Floor ring were observed on the emulator.
  - Suggested next step: retry as an instrumented test on the emulator in Phase 10, or with an explicit Robolectric device size (`@Config(qualifiers = "w411dp-h891dp")`) and `performTouchInput { click() }`.

### Closed

- **[WN-2] Unused resources until later phases** (closed in Phase 9: the 13 resources left unused after the placeholders were retired were removed; lint reports 0 `UnusedResources`)
  - Source phase: Phase 5
  - Plan reference: T023
  - Reason: `UnusedResources` lint warnings (16 after Phase 5, 14 after Phase 6, 10 after Phase 8) for utility icons and strings that Phases 6-9 use (archive, drag, edit, shield, status labels).
  - Suggested next step: Phase 10 confirms the count is 0 or removes what stayed unused.

- **[MT-1] Consecutive DataStore writes not covered by a local unit test** (closed in Phase 5: four consecutive theme writes and a relaunch verified on the emulator)
  - Source phase: Phase 2
  - Plan reference: T010
  - Reason: on Windows JVM test runs, DataStore cannot replace a file it just wrote (the OS refuses the rename), so each settings test writes once on a fresh file. Android devices and Linux CI do not have this limit.
  - Suggested next step: Phase 5 theme switching on the emulator exercises repeated writes; Phase 10 CI on Linux can run a multi-write test if one is added.
