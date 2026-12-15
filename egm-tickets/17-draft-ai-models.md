# Ticket 17: Trained draft AI models (pack passing, Winston and other modes)

Run `/egm:egm-brainstorm` with the following concept. This ticket depends on ticket 15 (the shared infrastructure for training data, reinforcement learning and AI selection). It is the first model ticket to build once ticket 15 has a design. Read tickets 03 and 15 first, and `docs/designs/winston-draft.md` if it exists.

## Concept

The current draft AI picks safe cards from the card rankings (`CardRanker`, `DraftRankCache`) and does it the same way every time. The author can always beat it in a draft. I want trained models that draft better and differently from run to run, and that decide what to pick based on the pool they are building.

Separate models, because the decisions differ:

1. **Pack-passing draft** (normal booster draft, sealed-style pools excluded): pick one card, or several (`DoublePick`), from a pack. Hidden information: only the seat's own pool and the pack in front of it are visible. Signals from what earlier seats took are inferable from what was passed.
2. **Winston draft:** take or pass a pile. See the Winston considerations in ticket 15's original text: the output is one value for taking against passing, the model must not assume 2 seats (Winston runs 2 to 8), and the AI must not see other piles or the real top of the deck.
3. **Other modes:** grid, list-based, auction (tickets 05 to 07). They are not built yet. Decide in the design which parts of the pool and card encoders they will reuse, and treat the mode heads as the part that differs.

## What I already decided

- Encoders for cards and pools can be shared between modes. Whether the mode heads are separate small models or separate outputs of one model is for the brainstorm to decide.
- Training data and rewards come from the infrastructure in ticket 15. The reward is how the drafted deck does in a gauntlet of games from the same pool, played by the current duel AI.
- The model must work for sets and cubes it has never seen, and for sets that have no rankings.
- The current AI stays. The model is a setting.

## Questions to drill into

- **Training signal:** a draft is about 45 picks that lead to one deck and then dozens of games before a win rate is stable. How many games per draft, and how many drafts per hour can the author's Mac run? Is a learned signal possible from fewer games, for example by combining the gauntlet result with the ranker's scores?
- **Bias from the duel AI:** a drafter that learns from the current duel AI's results learns which decks that AI can play. If the duel AI plays combo, token or mill decks badly, the drafter will avoid them. Is that acceptable?
- **Variety:** how does the model draft differently from run to run? A style or archetype input, sampling temperature, a personality per seat, or reward weights that differ per seat?
- **Rankings as input or baseline:** are `DraftRankCache` scores an input to the model, or only the baseline to beat?
- **Colour commitment and signals:** does the model have to learn these, or does a hand-written helper provide them as features?
- **Seats and hidden information:** pods of 2 to 8 seats, no peeking at other seats' packs or pools.
- **Measurement:** a pod where half the seats use the model and half use the ranker, with the same duel AI playing all decks, over a fixed number of seeded drafts. What win rate makes it a success?
- **Model size and runtime:** a draft decision is a small problem. Is a pure-Java forward pass enough, which removes ONNX Runtime and the Android and iOS packaging work?

## Likely objections to prepare for

- A drafter trained on a small number of drafts overfits to the sets it saw and will be worse than the ranker on new sets. Test on a held-out set.
- A drafter that mostly copies the ranker adds nothing. A drafter that does not copy it has to be better in games, which is expensive to measure.
- Self-play drafting can settle into pick patterns that only work against other copies of itself.
- Variety and strength pull in opposite directions: more varied picks are weaker on average.
- Modes that do not exist yet (grid, list, auction) cannot be trained or tested. Do not design for them beyond a shared encoder.

## Starting points in the code

`forge-gui/src/main/java/forge/gamemodes/limited/`: `BoosterDraftAI`, `LimitedPlayerAI`, `CardRanker`, `DraftRankCache`, `ReadDraftRankings`, `WinstonDraftAI`, `IBoosterDraft`, `LimitedPlayer`, `DraftPack`. Network: `net/draft/BoosterDraftHost.java`. Existing weights file: `winston-draft-weights.json`. `huig_finetune_winston.py` and `huig_network_docs/08-winston-draft-ai.md` document the existing tuning loop.

## Status

Not started. Waiting for the infrastructure design in ticket 15.

## Winston considerations (moved from ticket 15, added 2026-12-15 from the Winston brainstorm)

The Winston draft design (see `docs/designs/winston-draft.md`, if present in your checkout) puts a per-seat pile chooser behind a small interface so a model can replace the first heuristic. Things to settle in this ticket's design:

- **The decision is take or pass, for a whole pile.** The input is the visible pile (a list of cards), the seat's pool so far, the deck count and the pile's current size. The output is one number (value of taking against passing), so a model is a scorer that the chooser compares against the expected value of a blind draw. This is a smaller problem than picking one card from a pack.
- **Hidden information.** The AI may see only its own pool and the face-up pile, never the other piles or the real top of the deck.
- **A running quality tracker.** The first heuristic keeps a running estimate of what a good pick is in this pool (for example from the card rankings seen so far, or the average rank of what the seat has taken), because a cube of strong cards makes passing on off-colour cards more reasonable. A model could take that tracker as an input feature, or learn it.
- **Seat count.** Winston runs 2 to 8 seats, so a model must not assume 2. Seats are symmetric except for turn order.
- **Training data.** The headless Winston engine (events, fixed seed) can play many AI-only drafts quickly. Measure by pool quality, such as the sum of card rankings, or by the win rate of the built decks.
- **Interface.** Keep `PileChooser`-style calls (`decide(pile, pool, tracker) -> take or pass`) free of any Forge UI types so the implementation can change between Java weights and a different runtime.
- The Winston seam in the main checkout: `PileChooser` decides take or pass from a `PileView`, a `PickTracker` and the seat's pool, and `HeuristicPileChooser` is the baseline to beat. The review worktree did not contain these classes, so verify.
