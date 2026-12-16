# Ticket 20: Draft seat seam (any seat can be an AI, per seat)

This is a work ticket, not a brainstorm prompt. Do it first, before the rest of [ticket 15](15-ai-training-infrastructure.md). It is a refactor of live draft code. Players must not notice it.

## Problem

The draft code assumes seat 0 is the human and every other seat is a `LimitedPlayerAI`. Ticket 15 needs any seat to be an AI, and each seat to be chosen separately, so one draft can mix the current AI with a model. That needs these assumptions removed first.

## What to change (verified in code 2026-12-16)

`forge-gui/src/main/java/forge/gamemodes/limited/`:

- `BoosterDraft.computerChoose` loops from seat 1, so seat 0 never takes the AI path.
- `BoosterDraft.getPlayer(i)` returns the local player for 0 and `players.get(i - 1)` otherwise. This is off by one against the `players` list. `getComputerDecks` and `getOpposingPlayers` also assume seats 1 and up are AI.
- `createAIPlayer` hard-codes `LimitedPlayerAI` or `CommanderLimitedPlayerAI`. One hard cast is in `getComputerDecks` (around line 757). `instanceof LimitedPlayerAI` checks are in `BoosterDraft` (about lines 404, 448, 820) and `LimitedPlayer` (about lines 172, 469). Line numbers drift, so grep.
- `forge-gui/.../net/draft/BoosterDraftHost.java` tests `instanceof LimitedPlayerAI` five times (about lines 220, 246, 265, 354, 362).
- `setHumanSeats` already rebuilds seats as `LimitedPlayerAI` or plain `LimitedPlayer`. It is the existing seat-factory hook. Replace `createAIPlayer` and `setHumanSeats` with one seat factory. Do not add a third path.
- `LimitedPlayerAI.buildDeck` calls `new BoosterDeckBuilder` directly. Leave it alone here (deck seam is ticket 15), but do not make it harder to change.

Winston draft is already in the tree (`forge.gamemodes.limited.winston`: `WinstonGame`, `WinstonRunner`, `PileChooser`). Its pod is 2 to 8 seats. Check it has no seat-0 assumption of its own. `WinstonRunner` is built around a human seat (`WinstonGame.HUMAN`), so an AI-only Winston run drives `WinstonGame` directly. Do not change Winston rules.

## Out of scope

- Any model, plug-in interface, registry, setting or log. The seat factory only needs to let a caller say "this seat is AI X".
- Network draft model seats. Network draft must keep behaving as today.
- Unseeded `Collections.shuffle` fixes (ticket 21).

## Done when

- With default settings and a fixed seed, picks are identical before and after the change. Write this as a test that runs the draft with the old behaviour recorded.
- A draft with seat 0 set to the AI works, and an all-AI draft works.
- Commander draft, Winston draft and network draft still work (run each in the app, as the project conventions say, and check which jar you launch).
- No `instanceof LimitedPlayerAI` or cast to it remains in the draft code, unless one is unavoidable and has a comment saying why.

## Open choice

Generalise the live draft classes in place, or extract a pure draft engine that `BoosterDraft` calls. Prefer in place. Extract only if removing the casts gets messy.
