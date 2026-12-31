# Goaly Handbook (v0.1 Snapshot)

Frozen copy of `docs/handbooks/` as released in v0.1.0. The living handbook is in `docs/handbooks/`.

The handbook describes the codebase as it exists in v0.1.0. Each topic is grounded in the shipped code and names the files it describes. When code and handbook disagree, fix the handbook in the same change.

## Topics

| Topic | Covers |
|-------|--------|
| [Architecture overview](architecture.md) | Layers, manual dependency injection, navigation, incoming files, transactions, toolchain |
| [Data model](data-model.md) | Room tables and relations, validation, settings, the JSON blueprint and backup format |
| [Design system](design-system.md) | Color tokens, accents, typography, shape, spacing, motion, haptics |
| [Scoring](scoring.md) | Applicability, Target and Floor status, Floor Mode, closed weeks, streak, dial, XP |

## Related

- Domain glossary: [`CONTEXT.md`](../../../../../CONTEXT.md)
- Decisions: [`docs/decisions/`](../../../../decisions/README.md)
- Contributor notes for agents: [`CLAUDE.md`](../../../../../CLAUDE.md)

## Format

The topics are Markdown only. A generated HTML reading view is not built yet; see QG-2 in [`docs/releases/v0/v0.1/known-gaps.md`](../../../../releases/v0/v0.1/known-gaps.md).
