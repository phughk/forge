# Ticket 13: Mobile adoption of the draft setup screen

Run `/egm:egm-brainstorm` with the following concept. Do this after ticket 01 has shipped on desktop.

## Concept

Ticket 01 ships the pack-row setup screen on desktop (Swing) only. The mobile `NewDraftScreen` (libGDX) still shows a description and a Start button that opens the old pool-type modal chain. This ticket moves mobile to the same model.

## Decisions already taken

- **Desktop first.** Until this ticket ships, mobile keeps the old modals, which stay supported through the old `BoosterDraft.createDraft` factories (ticket 01 keeps them as thin adapters).
- **Shared model.** The row list, cascade function, default rule, fallback chain, pack builder and validator live in `forge-gui` with no UI imports, so mobile reuses them. Mobile writes only the screen.
- **One default action.** The default path (3 play boosters of the newest set) must still be one tap on mobile.
- **Blocking work off the UI thread.** Pack building runs in the game thread, as `NewDraftScreen.startMatch` does today with `ThreadUtil.invokeInGameThread`, and shows `LoadingOverlay`.

## Starting points in the code

- `forge-gui-mobile/src/forge/screens/limited/NewDraftScreen.java`, `DraftingProcessScreen`, `NetworkDraftingProcessScreen`
- `forge-gui/src/main/java/forge/gamemodes/limited/BoosterDraft.java` (`choosePicks`)

## Questions to drill into

- A row list with per-row fields is a lot of controls on a phone screen. Is a one-line text summary per row, with a detail view on tap, enough?
- Does ticket 10's text form of a recipe (one line per row) help mobile and sharing?
- What breaks in Adventure mode, which also uses draft events (`AdventureEventData`)?

## Likely objections to prepare for

- The mobile screen toolkit has no ready list-with-inline-editing component. How much new UI code does this need?
- Two flows (old modals and new screen) coexisting for a release doubles testing.
