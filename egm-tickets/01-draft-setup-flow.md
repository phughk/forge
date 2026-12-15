# Ticket 01: Draft setup flow and booster configuration

Run `/egm:egm-brainstorm` with the following concept.

## Concept

Starting a draft in Forge takes several separate decisions across clunky screens, and there is no easy way to choose rules, packs, and booster shape in one place. I want a setup flow where I can quickly pick:

- The draft mode (booster, Winston, grid, list, auction; only the first two exist today).
- The pool: which sets, cube, or custom pack list.
- The number of boosters per player. Sometimes 3, sometimes more.
- The booster format. Standard is the default, but I sometimes want a different number of commons, uncommons, and rares (and possibly other slots).
- The mode's own rules (see the mode tickets).

## Starting points in the code

- Desktop: `VSubmenuDraft`, `CSubmenuDraft`, `VSubmenuWinston`, `CSubmenuWinston`
- Mobile: `NewDraftScreen`
- Pool and pack definitions: `LimitedPoolType`, `CustomLimited`, `DraftPack`, `BoosterDraft`
- Check how `BoosterDraft` generates packs and where the rarity slot counts are fixed today.

## Questions to drill into

- What exactly is the current click path, and which step is the worst?
- Is the real need fewer screens, or more control, or both? These pull in opposite directions.
- Should booster formats be saved as named presets? Where are they stored?
- Does every mode share one setup screen, or does each mode get its own with a shared pack picker?
- Desktop only, or mobile too?
- Does the format apply to every pack in the draft, or can pack 1 differ from pack 2?

## Likely objections to prepare for

- Existing code may already support custom slot counts through `CustomLimited`; the gap could be UI only.
- Adding options often makes the flow slower for the common case. How does the default path stay at one or two clicks?
- Saved presets add a file format that needs versioning.

## Status

Designed in `docs/designs/draft-setup-flow.md` (reviewed, not yet implemented). It covers the setup panel in the Draft submenu, pack rows of sets and cubes, pod size 2 to 8, a pick count of 1 to 4 or `FirstPick` per row, and named booster types (`BoosterType=`) in 33 edition files. Tickets 10, 11, 12 and 14 keep what the design leaves out; see each ticket's Status section.
