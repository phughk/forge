# Ticket 11: Per-pack pick counts and the pick rule model

Run `/egm:egm-brainstorm` with the following concept. Do this after ticket 01, and after ticket 04 has decided the mode contract.

## Concept

A booster draft today has one pick rule for the whole draft. The user wants a pick count per pack: pack 1 can be pick-2 and pack 2 pick-1, or pick-3 or pick-4. Each set has a default (for example, a set may recommend pick-2), and the user can override it for any pack. This applies to booster draft only. Winston and grid have no pick rule. Auction uses a lot size, which belongs to ticket 07.

## Decisions already taken

- **Not in the first release of ticket 01.** The first release keeps the set's recommended pick rule for the whole draft. This ticket then replaces it.
- **Model.** Replace `DraftOptions.DoublePick` (four values: `NEVER`, `FIRST_PICK`, `WHEN_POD_SIZE_IS_4`, `ALWAYS`) with an integer pick count per pack. The old values are read from edition data and converted. `NEVER` is 1, `ALWAYS` is 2. `FIRST_PICK` and `WHEN_POD_SIZE_IS_4` need an explicit mapping decided in this ticket.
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
