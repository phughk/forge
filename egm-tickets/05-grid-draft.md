# Ticket 05: Grid draft

Run `/egm:egm-brainstorm` with the following concept.

## Concept

Add a grid draft mode. Cards are laid out in a grid. On their turn, a player picks a row or a column and takes all cards in it. Replacement rules are configurable: picked cells are either refilled from the pool or left empty.

## Questions to drill into

- Grid size and player count: fixed (3x3, 2 players) or configurable?
- Refill rules: what exactly are the options, and when does a grid end?
- Where do the cards come from: boosters, a cube, or a custom list? How does this connect to ticket 01?
- How does the AI value a row or column versus single cards? Can it reuse the card ranking in `BoosterDraftAI` / `CardRanker`?
- Does it need to work over the network?
- UI: how are rows and columns selected on desktop and, if needed, mobile?

## Likely objections to prepare for

- Row/column values for AI need a heuristic that accounts for colors already picked; the simplest version (sum of card ranks) may produce poor decks.
- The grid draft is usually a 2-player format. The user may want more players, which changes the turn order and how cards run out.
