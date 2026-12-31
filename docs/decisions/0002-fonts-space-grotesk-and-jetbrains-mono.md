# 0002 Fonts: Space Grotesk and JetBrains Mono

**Status:** Accepted
**Date:** 2026-12-30
**Decided by:** project owner, at v0.1.0 plan approval

## Context

The spec asked for a geometric display sans and a monospace face with tabular figures for live numbers, so counters never change width. Candidates were Space Grotesk, Plus Jakarta Sans, and the families used in the reference projects.

## Decision

- **Space Grotesk** (variable, SemiBold) for display, headline, and title roles.
- **JetBrains Mono** (variable) with `tnum` for every changing number (`GoalyType.metric*`).
- Body and label roles stay on the system sans for small-size legibility.
- Both fonts are bundled in `res/font/`, with their SIL Open Font License texts in `assets/licenses/`.

## Consequences

- Fonts are available offline and render the same on every device.
- About 0.3 MB added to the APK for the two variable fonts (137 KB and 187 KB).
- The license texts must ship with the app and stay with any copy of the font files.
