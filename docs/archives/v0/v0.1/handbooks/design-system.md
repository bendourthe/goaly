# Design System

The design system lives in `app/src/main/java/com/bendourthe/goaly/ui/theme/`. It aims for a calm, crafted look: depth comes from tonal surfaces and 1 dp hairlines, never from shadows, gradients, or blur. `GoalyTheme` wires every token below into Material 3 and into Goaly's own composition locals.

## Color

`Color.kt` defines a full Material 3 `ColorScheme` for each theme plus `GoalyColors` (hairline and status colors) through `LocalGoalyColors`.

| Token | Dark (Matte Obsidian) | Light (Warm Paper) |
|-------|-----------------------|--------------------|
| Canvas (`background`, `surface`) | `#0A0C0F` | `#F6F5F2` |
| Surface level 1, cards (`surfaceContainerLow` / lowest) | `#13161C` | `#FFFFFF` |
| Surface level 2, interactive (`surfaceContainerHigh`) | `#1B2029` | `#EFECE6` |
| Hairline border | `#222732` | `#E4E2DC` |
| Primary text | `#F2F4F7` | `#14171C` |
| Secondary text | `#8A93A2` | `#5C6470` |
| Muted grid (`outline`) | `#2C3340` | `#DCDAD3` |

`inversePrimary` (the snackbar action color) is sage, so no Material default purple can appear.

The user picks a theme in Settings: System, Light, or Dark. The choice is stored in DataStore and applied before the first frame.

## Category Accents

`AccentPalette.kt` maps each `AccentKey` to a dark-theme and a light-theme value, so the accent keeps its contrast on both canvases.

| Accent | Dark | Light |
|--------|------|-------|
| Burnt Amber | `#E08A3C` | `#C46D20` |
| Sage Emerald | `#5FA682` | `#3D805E` |
| Slate Blue | `#5D89B3` | `#3B6894` |
| Brushed Titanium | `#B4BECC` | `#525C6A` |
| Terracotta Coral | `#D96B52` | `#BA4E36` |
| Ochre Gold | `#CFA64B` | `#A88128` |
| Deep Teal | `#4E9A9A` | `#2E7878` |
| Muted Plum | `#9A7AA0` | `#78587E` |

An unknown stored accent falls back to Slate Blue.

## Typography

Two bundled variable fonts, both under the SIL Open Font License (license texts in `app/src/main/assets/licenses/`). See [ADR 0002](../../../../decisions/0002-fonts-space-grotesk-and-jetbrains-mono.md).

- **Space Grotesk** (SemiBold) for display, headline, and title roles.
- **System sans** for body and label roles, for legibility at small sizes.
- **JetBrains Mono** with tabular figures (`fontFeatureSettings = "tnum"`) for every number that changes: `GoalyType.metricLarge` (40 sp), `metric` (20 sp), and `metricSmall` (13 sp). Live counters never change width.

## Shape and Spacing

| Scale | Values |
|-------|--------|
| Corner radius (`GoalyShapes`) | xs 6, sm 10, md 14, lg 20, xl 28 dp, plus pill |
| Spacing (`GoalySpacing`) | 4, 8, 12, 16, 20, 24, 32, 48 dp |

`GoalyCard` is the standard surface: a level-1 fill, a 1 dp hairline border, and zero tonal or shadow elevation.

## Motion

`GoalyMotion` holds every animation spec:

- Dial arcs sweep with a spring (damping 0.82, stiffness 180).
- Pushed screens fade out in 140 ms, then fade in over 220 ms with a 12 percent horizontal drift.
- Tabs cross-fade.

When the system animator duration scale is 0, `LocalReduceMotion` is true and every spec becomes a snap or no transition.

## Haptics

`GoalyHaptics` (through `LocalGoalyHaptics`) names each tactile moment once, so screens never pick raw feedback types:

| Call | Used for | Feedback type |
|------|----------|---------------|
| `tick` | Selecting an option, a counter step, a quick-log chip tap | `SegmentTick` |
| `stepTick` | Moving between Daily Pulse wizard cards | `SegmentFrequentTick` |
| `confirm` | Saving a category or metric, finishing the Daily Pulse | `Confirm` |
| `reject` | A refused action on the Dial or Goals screen | `Reject` |
| `shieldOn` / `shieldOff` | The Floor Mode toggle | `ToggleOn` / `ToggleOff` |
| `dragStart` | Starting a reorder drag, long-pressing a quick-log chip | `LongPress` |

The Settings haptics switch replaces the implementation with a silent one; no call site checks the flag.

## Icons and Copy

- Icons are vector drawables in `res/drawable/`. Category icons are chosen from a fixed set in `CategoryIcons.kt`; an unknown icon key falls back to the flag icon.
- Copy is short, calm, and candid. Placeholder states name the release that brings the feature ("Weekly ritual arrives in v0.2") instead of showing an empty screen.
