# Ticket 11: Per-pack pick counts and the pick rule model

Run `/egm:egm-brainstorm` with the following concept. Do this after ticket 01, and after ticket 04 has decided the mode contract.

## Concept

A booster draft today has one pick rule for the whole draft. The user wants a pick count per pack: pack 1 can be pick-2 and pack 2 pick-1, or pick-3 or pick-4. Each set has a default (for example, a set may recommend pick-2), and the user can override it for any pack. This applies to booster draft only. Winston and grid have no pick rule. Auction uses a lot size, which belongs to ticket 07.

## Decisions already taken

- **In the first release of ticket 01 (author decision).** The core change, an integer pick count per pack, ships with the pack rows. This ticket now covers what is left: the `FirstPick` special case for Double Masters and Double Masters 2022, AI quality when taking 3 or more cards from one pack, and the old-save and network compatibility checks. Research found that the host, AI and pick UIs already work for any n, and that only `keepsPackAfterPick` (`BoosterDraft.java:511`), the enum and parser, the labels, and the `eventPicks:` event tag and view need to change.
- **Model.** Replace `DraftOptions.DoublePick` (four values: `NEVER`, `FIRST_PICK`, `WHEN_POD_SIZE_IS_4`, `ALWAYS`) with an integer n per pack. The author's meaning: n cards each time the pack is passed to a player. The old values are read from edition data and converted: `NEVER` is 1, `ALWAYS` is 2, and `WHEN_POD_SIZE_IS_4` resolves against pod size when the draft is built (2 at 4 players, otherwise 1), as `DoublePick.resolve` does today. `keepsPackAfterPick` currently tests `draftedThisRound % 2 == 1`, so it only knows about two picks and needs a general rule ("keep the pack while picks this pass are below n").
- **Legacy `FIRST_PICK`.** Double Masters and Double Masters 2022 use `DoublePick=FirstPick` (the first pick of each pack is a double, later passes are single). This is not part of the user's pick-n feature, so the user-facing value stays one integer. Those two sets need an extra internal representation ("2 on the first look, then 1"), shown on the row as a labeled set default. Decide in this ticket whether it stays as a special case or is dropped.
- **Where the count lives.** In the booster draft mode's own per-row field, not in the shared pack row. The shared row holds pack content only (see ticket 01, objection O4).
- **Inheritance.** Pick count follows the same "inherited or manually set" rule as the other row fields.
- **Edge cases to define, not skip.** A pack whose size does not divide evenly by the pick count takes fewer cards in the last round. A pack too small for pick-n across the whole table is a validation error at confirm.

## Starting points in the code

- `forge-core/src/main/java/forge/card/DraftOptions.java`
- `BoosterDraft.java`: `keepsPackAfterPick` (line 505), the first-set logic around lines 193-203 and 318-331, `PICK_RULES`, `picksLabel`, `markSetDefault`
- `forge-gui/src/main/java/forge/gamemodes/net/draft/BoosterDraftHost.java` (line 185 reads `keepsPackAfterPick`)
- `DraftPicksSelector` (desktop dialog), `BoosterDraft.choosePicks` (mobile)

## Questions to drill into

- How does the network host and client protocol carry a per-pack count? Do old clients still join?
- How does AI drafting (`BoosterDraftAI`, `LimitedPlayerAI`) behave with pick-3 or pick-4? Does it need a change to its pick order?
- Is the pick count needed per round within a pack, or per pack only? (The author said per pack.)

## Likely objections to prepare for

- This changes the draft state that the network host reads every pick. A bug here breaks multiplayer drafts.
- Few sets recommend anything but pick-1 or pick-2. Is arbitrary n worth the work?

## Status

The core of this ticket ships in `docs/designs/draft-setup-flow.md`: `PickRule` (first-pass and later-pass counts, 1 to 4, with `FIRST_PICK`), a per-round pick rule in `BoosterDraft`, and counters on `DraftPack` that make `keepsPackAfterPick` correct offline and on the network host. What stays here: AI quality when taking 3 or more cards from one pack, and the network event's tag and view, which still carry `DoublePick` (moved to ticket 14).
