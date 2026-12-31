# Known Gaps -- v0.1

**Status**: in-progress
**Last updated**: 2026-12-30 (Phase 10)

Tags: `[NI]` not implemented, `[DF]` deferred, `[BG]` bug, `[MT]` missing test, `[WN]` warning, `[QG]` quality gate.

## v0.1.0

**Summary**: 19 open (6 NI, 5 BG, 3 MT, 2 WN, 2 QG, 1 DF), 4 closed (MT-1, WN-2, NI-0, DF-2). Phase 10 reconciled every item; the dispositions are in `development/v0.1.0-last-phase-evidence.md` under `## Known-gaps reconciliation`.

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
  - Phase 10 disposition: partly resolved. `status_report.py` renders the full report when given a snapshot built from `plan_status.py` counts and git commit times; `status_snapshot.py` itself was not retried. Owner: Nexus-Hub tooling, outside this repository.

- **[MT-2] No Robolectric Compose test for the quick-log chip tap**
  - Source phase: Phase 8
  - Plan reference: T035 (planned `DialScreenTest`, cut-line item 2)
  - Reason: under Robolectric the chip tap never reached the `combinedClickable` (no haptic call, no stored log), even after scrolling it into view; three iterations did not resolve it. Quick log, undo, the double-tap guard, and the Floor toggle are covered by `DialViewModelTest`, and the chip tap, snackbar, Undo, and Floor ring were observed on the emulator.
  - Suggested next step: retry as an instrumented test on the emulator in Phase 10, or with an explicit Robolectric device size (`@Config(qualifiers = "w411dp-h891dp")`) and `performTouchInput { click() }`.
  - Phase 10 disposition: still open. Phase 10 drove the chip tap on the emulator again (Definition of Done steps 3 and 5) instead of adding an instrumented test, because no instrumented test source set exists yet. Owner: next plan (v0.2.0), together with MT-3.

- **[MT-3] UI-layer line coverage below the 80 percent target**
  - Source phase: Phase 10
  - Plan reference: T048
  - Reason: overall line coverage is 73.5 percent (5271 of 7167 lines; branch 54.3 percent). Domain packages are 89 to 100 percent and data packages 86 to 98 percent (the `data/db` package reads 24.7 percent only because Room's generated `GoalyDatabase_Impl` is counted there). Compose UI packages are 0 to 63 percent, except Settings (93 percent) and Progress (100 percent), because Robolectric screen tests cover the main paths only and no instrumented tests exist (see MT-2, MT-4).
  - Suggested next step: add an `androidTest` source set with Compose UI tests for the Dial, Goals editors, and Daily Pulse flow in v0.2.0; gate CI on coverage once it exceeds 80 percent.

- **[MT-4] No end-to-end Compose test for the Daily Pulse flow**
  - Source phase: Phase 9 (found by the Phase 10 convergence review)
  - Plan reference: T038, T039
  - Reason: `DailyPulseViewModelTest` and `CompleteDailyPulseTest` cover the logic, and the wizard was driven on the emulator (Definition of Done step 5, including a rerun), but no automated UI test walks the three cards and the summary.
  - Suggested next step: add `DailyPulseFlowTest` with the instrumented tests planned for MT-3.

- **[QG-2] Handbook has no generated HTML reading view**
  - Source phase: Phase 10
  - Plan reference: T042 (10.3 living docs architecture)
  - Reason: the four handbook topics were written in Markdown from the shipped code. The `technical-documentation` handbook-refresh procedure also expects a generated dual-view HTML handbook with a presentation mode, a source map, and a browser check; that build was not set up, because v0.1.0 has no documentation site and the spec did not ask for one.
  - Suggested next step: run the handbook refresh (`/update docs`) when a reading site is wanted, generating HTML from the Markdown topics; Markdown stays the source of truth.

- **[WN-3] Disabled segmented control label has low contrast**
  - Source phase: Phase 10 (Tier 3 deep pass)
  - Plan reference: T026 (Settings), T045
  - Reason: when week start is locked, the selected segment keeps its light pill while its label takes the disabled color, so "Sunday" is hard to read in Dark theme. Disabled controls are exempt from WCAG contrast rules, but the current value should stay legible.
  - Suggested next step: render the selected label of a disabled segmented control in the secondary text color instead of the disabled color.

- **[NI-1] Milestone checklist items cannot be reordered by drag**
  - Source phase: Phase 6 (found by the Phase 10 convergence review)
  - Plan reference: T027 (metric editor)
  - Reason: `MetricEditorViewModel.moveTask` exists and is tested, but the editor has no drag handle wired to it; items keep their creation order.
  - Suggested next step: reuse the `sh.calvin.reorderable` list from the Goals screen in the task list.

- **[NI-2] Daily Pulse skips scheduled activities with no slot today**
  - Source phase: Phase 9 (convergence review)
  - Plan reference: T038
  - Reason: `BuildDailyPulse` lists a scheduled activity only when one of its slots falls today. A scheduled activity with no slots never appears in the Pulse; it can still be quick-logged from the Dial.
  - Suggested next step: decide in v0.3.0 (smart schedule) whether slot-less sessions join the habit card or prompt the user to add a slot.

- **[NI-3] Category detail cannot log non-weekly counters**
  - Source phase: Phase 8 (convergence review)
  - Plan reference: T034
  - Reason: quick logging targets scored items; counters with a biweekly, monthly, or quarterly cadence are not scored in v0.1 and have no log action.
  - Suggested next step: add logging for every cadence when v0.2.0 defines those periods.

- **[NI-4] Daily Pulse back gesture has no predictive preview**
  - Source phase: Phase 9 (convergence review)
  - Plan reference: T037
  - Reason: the wizard uses `BackHandler` (step back, then exit), so Android 14+ shows no predictive back preview inside the wizard.
  - Suggested next step: switch the wizard to `PredictiveBackHandler` and animate the card with the gesture progress.

- **[NI-5] Dial is one merged accessibility node with no per-category labels**
  - Source phase: Phase 8 (convergence review)
  - Plan reference: T033
  - Reason: `RadialDial` merges its segments into one content description, and segments carry no visible goal labels; TalkBack reads the summary but cannot focus one category.
  - Suggested next step: expose each segment as a focusable semantics node with its name and progress, and test it with TalkBack.

- **[NI-6] Editors use dialogs where the spec suggests bottom sheets, and Save stays enabled on invalid input**
  - Source phase: Phases 6 to 8 (convergence review)
  - Plan reference: T027, T034
  - Reason: confirmations and pickers use `AlertDialog`; editors show the validation message after Save instead of disabling Save. The XP counter on the Dial does not reserve width, so it can shift when digits are added.
  - Suggested next step: a UI polish pass in v0.2.0.

- **[BG-1] A clock set forward once leaves the Dial empty until that date**
  - Source phase: Phase 10 (adversarial review, finding 6)
  - Plan reference: T013, T033
  - Reason: metrics created while the device clock was in the future are not applicable to earlier weeks, and `CloseWeeks` waits until the stored future week. The same applies to a backup with future `createdAt` values.
  - Suggested next step: clamp `createdAt` to the current time on write and on restore, and ignore stored weeks after the current week.

- **[BG-2] Duplicate metric keys in a crafted backup attach history to the last metric**
  - Source phase: Phase 10 (adversarial review, finding 8)
  - Plan reference: T017
  - Reason: Goaly's own exports never repeat keys, but a hand-edited backup with two metrics keyed alike maps every log of that key to the second metric without a report. Slot ownership was fixed in Phase 10.
  - Suggested next step: report duplicate category, metric, and slot keys as skipped items during restore.

- **[BG-3] Daily Pulse writes from the plan built when it opened**
  - Source phase: Phase 10 (adversarial review, finding 10)
  - Plan reference: T039
  - Reason: archiving a metric while the wizard is open still logs it; deleting its category makes Finish fail on every retry; finishing after midnight writes to the previous day.
  - Suggested next step: re-read each metric inside the transaction, skip inactive ones, and rebuild the plan when the day changed.

- **[BG-4] Week closing runs on the main thread and the open week does not roll over at midnight**
  - Source phase: Phase 10 (adversarial review, finding 11)
  - Plan reference: T013, T033
  - Reason: `ObserveDialState` runs `CloseWeeks` and scoring in the collector's context (Main); a very long gap (for example a restored backup from 1900) takes several launches of 520 weeks each. The open-week window is computed once, so a Dial left open across the week boundary keeps showing the old week.
  - Suggested next step: move the flow to `Dispatchers.Default` and drive the window from a day ticker.

- **[BG-5] Very large backups are not capped on restore**
  - Source phase: Phase 10 (adversarial review, finding 9)
  - Plan reference: T017
  - Reason: blueprint import now caps categories and metrics, but a confirmed backup restore keeps every category, because a backup is the user's own data. The preview shows the counts before anything is replaced.
  - Suggested next step: measure Dial performance with 200 or more active categories and set a restore limit if needed.

- **[DF-1] No branch protection or required check on GitHub**
  - Source phase: Phase 10
  - Plan reference: T044
  - Reason: the owner approved the CI workflow, which runs one `build` check on every pull request into `develop` or `main`. GitHub does not yet require that check before merging, because branch protection is a repository setting this plan does not change.
  - Suggested next step: in GitHub, Settings > Branches, protect `develop` and `main` and mark `build` as required.

### Closed

- **[DF-2] Branch publication and integration pull request** (closed in Phase 10: pull request #1 merged into `develop` at `6d0c66b` after the `build` check passed)
  - Source phase: Phase 10
  - Plan reference: T049
  - Reason: publication needed the owner's approval.
  - Suggested next step: none.

- **[NI-0] Category names limited to 40 characters** (closed in Phase 10: kept by design)
  - Source phase: Phase 6 (convergence review noted the limit was not in the spec)
  - Plan reference: T027
  - Reason: the 40-character limit keeps names readable on dial labels and chips; the importer now applies the same limit.
  - Suggested next step: none.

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
