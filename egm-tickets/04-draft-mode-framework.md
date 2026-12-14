# Ticket 04: Shared structure for draft modes

Run `/egm:egm-brainstorm` with the following concept. Do this after tickets 01 to 03, so it is based on what Winston actually needed.

## Concept

Booster draft and Winston draft each have their own engine class and their own UI controller. Three more modes are planned (grid, list, auction). Decide whether to introduce a shared draft-mode interface, and if so, what it covers: state, turn model, AI hook, UI hook, setup options, and network support.

## Starting points in the code

- `IBoosterDraft`, `BoosterDraft`, `WinstonDraft`, `LimitedPlayer`, `LimitedPlayerAI`
- `BoosterDraftHost` (network)
- `CEditorDraftingProcess`, `CEditorWinstonProcess`

## Questions to drill into

- What do the existing two modes actually share? Name the shared code, not the shared idea.
- Do the three new modes have a common turn model? Grid is turn-based, list is real-time, auction is bid-based. They may not.
- Is a framework needed at all, or are three separate classes with a shared setup screen enough?

## Likely objections to prepare for

- An abstraction designed before the new modes exist usually fits none of them. The strongest alternative is to build grid first, then extract.
- The upstream project (Card-Forge/forge) may reject large structural changes in a feature PR. Check `CONTRIBUTING.md`.
