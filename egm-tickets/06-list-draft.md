# Ticket 06: List-based draft

Run `/egm:egm-brainstorm` with the following concept.

## Concept

Add a list draft mode. All cards are visible and pickable. Each round, every player picks one card. If two players pick the same card in the same round, the one who picked first gets it. AI players use a configurable delay (random between a min and max) before picking, so a human has a chance to win a contested card.

## Questions to drill into

- Is this real-time (clock-driven rounds) or turn-based with a timer? "Picks at the same time" implies real-time.
- What happens to the loser of a conflict: do they pick again within the round, or lose the pick?
- When does a round end: when all players have picked, or after a timer?
- Where does the list come from: boosters merged together, a cube, a custom list? How many cards in total, and how many picks per player?
- Is the race meaningful in a solo game against AI, or would a simple simultaneous reveal do the same job? What does the delay add?
- How does it work over the network, where latency affects "first"?

## Likely objections to prepare for

- Real-time picking needs thread-safe state and a deterministic tie-break; this is different from everything else in `limited/`.
- With a configurable AI delay, the human's reaction speed decides results. That may frustrate players and makes testing hard.
