# Ticket 18: Trained deck-building AI models (40+, 60+ and 100-card Commander)

Run `/egm:egm-brainstorm` with the following concept. This ticket depends on ticket 15 (shared infrastructure). It is closely linked to ticket 17: a drafter and a deck builder should agree on what a good deck is. Read tickets 15 and 17 first.

## Concept

The current AI builds easy decks. `LimitedDeckBuilder`, `LimitedDeckEvaluator` and `CardThemedDeckBuilder` build from the card ranker and a fixed template, and the result is predictable. I want trained models that choose which cards from a pool make the deck, how many lands to play, and how large the deck is, for three formats:

1. **Limited, 40-card minimum.** The minimum is a minimum, not exactly 40. Larger decks are allowed to counter mill decks, especially in sealed. A baseline template exists as a starting prior: 17 lands, 16 creatures, 7 spells, two colours, a sensible curve.
2. **Constructed-style, 60-card minimum.**
3. **Commander, 100 cards,** with a commander and a colour identity.

## What I already decided

- The template is a starting prior, not a reward. The model may move away from it, and gauntlet results decide whether that works. A bonus for deviating is not used, because it rewards lucky outliers.
- The model does not copy `CardRanker`. The ranker can seed the starting point.
- The reward comes from gauntlets: decks from the same pool, played by the same duel AI, ranked by outcome. A reward adapted to the deck (for example, a mill deck is helped by cards put in the graveyard) can speed up learning, but the real reward is win or loss.
- Human-built decks and human games are logged where the player allows it, and used as training and test data.
- The current AI stays. The model is a setting.

## Questions to drill into

- **Output:** does the model rank the cards in the pool and a separate rule picks the cut, or does it build the deck step by step, one card at a time? How is land count chosen?
- **Deck size:** how does the model decide to go above the minimum? How far above is allowed?
- **Commander:** colour identity and singleton rules limit the choices. Is Commander a separate model, or the same model with a rules mask? Is it in the first slice?
- **Evaluation cost:** one deck needs dozens of games for a stable win rate. Could a cheaper proxy rank decks first (a learned deck-strength score trained on past gauntlets)?
- **Interaction with ticket 17:** if the drafter is trained against decks from the builder, and the builder against decks from the drafter, which is frozen while the other trains?
- **Unseen cards:** the card encoder is built from card script fields, so new sets get vectors. How is this tested?
- **Variety:** two builds from the same pool should not always be identical. Same options as in ticket 17.

## Likely objections to prepare for

- Gauntlet results depend on how well the duel AI pilots each deck. Decks that the duel AI plays badly will be built less.
- Small data overfits. A deck builder trained on a handful of pools may just memorise them.
- The model will learn to build decks that beat the AI's weaknesses, not decks that are good against people.
- Commander's 100-card singleton space is much larger, and Commander games are four players. The duel AI behind the gauntlet is weakest there.

## Starting points in the code

`forge-gui/src/main/java/forge/gamemodes/limited/`: `LimitedDeckBuilder`, `LimitedDeckEvaluator`, `CardThemedDeckBuilder`, `CardRanker`, `DraftRankCache`. Constructed and Commander builders live elsewhere in `forge-gui` and `forge-ai` (find them before the design starts, for example `DeckGenerator` classes and `AiPlayDecision` helpers).

## Status

Not started. Waiting for the infrastructure design in ticket 15.
