# Ticket 15: AI training infrastructure (data collection, reinforcement learning, selectable AI)

**Scope change, 2026-12-15:** this ticket is now the shared infrastructure only. The models themselves moved to ticket 17 (drafting), ticket 18 (deck building) and ticket 19 (dueling). The infrastructure covers: (1) collecting training data as compact, forward-compatible game logs, (2) reinforcement learning infrastructure (headless runners, a league, paired seeds, gauntlets, evaluation), and (3) plugging a custom AI into the settings, with a fallback to the current AI. Draft picking and deck building have priority over dueling. The text below is the original concept and is partly out of date. The first brainstorm's findings are in `concepts_brief.md` (in the brainstorm workspace); they apply mostly to duelling and are carried into ticket 19.

Run `/egm:egm-brainstorm` with the following concept. This ticket is independent of tickets 01 to 14. It touches the same AI classes as tickets 03 and 07, so read those first if they are done.

## Concept

I want to train small models in Python, export them as files, and load them in Forge on desktop and Android. The models would make three kinds of decisions:

1. **Draft picking:** which card to take from a pack or pile.
2. **Deck construction:** which cards from a pool make the deck, and how many lands.
3. **Dueling:** which action to take during a game.

I have three candidate model designs. I do not know which fits which decision, and I want the brainstorm to compare them.

### Design A: opcode-based sequence model

State is serialized into a token sequence, and the model emits decisions as tokens (opcodes plus arguments). Think of a small language model over a game-specific vocabulary. `llm_spec/dsl_prototype/` is an empty directory in the repo and looks like an earlier start on this idea.

### Design B: several encoders feeding a decision model

Separate encoders handle different situations (for example: card, pool, board, hand, stack). Their outputs feed one decision model. I do not know how the pieces should connect. The brainstorm should propose concrete options, such as shared embeddings, per-situation heads, or a fixed-size pooled vector.

### Design C: hand-picked features into a simple model

Work out which parameters matter, normalise them, and feed a linear model or another simple one (small MLP, gradient-boosted trees). This is the same shape as the Winston weights today: `WinstonDraftAI` reads tuned values from `winston-draft-weights.json`.

## Runtime constraints (already researched)

- Forge is Java 17. Android targets API 35 with `arm64-v8a`, `armeabi-v7a`, `x86` and `x86_64` native libraries. There is also a `forge-gui-ios` module (RoboVM).
- `forge-ai` has no ML dependency today.
- **Plain data plus Java forward pass:** works for designs C and small MLPs. No new dependencies, no native libraries, works on iOS. Cannot run sequence models or transformers without a lot of hand-written code.
- **ONNX Runtime:** has a Java API (`OrtEnvironment.createSession(byte[], SessionOptions)`). Artifacts are `com.microsoft.onnxruntime:onnxruntime` for desktop and `com.microsoft.onnxruntime:onnxruntime-android` for Android. It runs designs A and B. It adds native libraries per ABI, which grows the APK, and needs ProGuard keep rules for `ai.onnxruntime.**`. iOS is unresolved.
- **GPU:** ONNX Runtime uses the CPU by default. CUDA needs the GPU artifact plus a CUDA and cuDNN install, so it cannot ship to ordinary players. Android NNAPI varies by device and is deprecated in newer Android releases. For small models and small batches the CPU is usually faster anyway. Treat any GPU provider as opt-in with a CPU fallback.
- TensorFlow Lite, PyTorch Mobile, ExecuTorch and DJL were considered and set aside because their desktop Java or Android support is weak. Revisit only if ONNX Runtime fails a requirement.

## Starting points in the code

- `forge-gui/src/main/java/forge/gamemodes/limited/`: `BoosterDraftAI`, `LimitedPlayerAI`, `CardRanker`, `DraftRankCache`, `ReadDraftRankings`, `WinstonDraftAI`, `LimitedDeckBuilder`, `LimitedDeckEvaluator`, `CardThemedDeckBuilder`.
- `forge-ai/src/main/java/forge/ai/`: `AiController`, `PlayerControllerAi`, `AiAttackController`, `AiBlockController`, and `simulation/` (`GameSimulator`, `GameStateEvaluator`, `StrategicEvaluator`, `SpellAbilityPicker`). `GameStateEvaluator` is the most likely replacement point for a learned evaluation function.
- `huig_finetune_winston.py` and `huig_network_docs/08-winston-draft-ai.md`: the existing tuning loop and weights file. Read them to see how training data, tuning and loading already work.
- `main.py`, `pyproject.toml` and `uv.lock` in the repo root: Python tooling already present.
- `forge-lda/`: a separate module. Check whether it is related before deciding anything.

## Questions to drill into

- **Which decision first?** Draft picking and deck construction have small action spaces and an existing heuristic baseline (`CardRanker`, deck builders). Dueling has a huge, rules-engine-defined action space. Is it realistic to start with dueling at all?
- **Where does training data come from?** Options: `DraftRankCache` and the draft ranking files, logged human drafts (`IDraftLog`), self-play through the existing simulation AI, or AI-versus-AI games run headless. How many games can the engine play per hour, given the 5-second per-decision watchdog noted in `huig_finetune_winston.py`?
- **What does the model replace?** The whole decision, or one term inside an existing heuristic (for example, the evaluation function in `GameStateEvaluator`)? Replacing a term is lower risk and keeps the current AI as a fallback.
- **What is the dueling model's output?** It cannot invent actions. Does it rank the legal actions the engine already enumerates, or emit opcodes that something validates? Design A needs an answer here before anything else.
- **How are cards represented?** Forge has tens of thousands of cards and new sets every few months. Options: card-ID embeddings (break on unseen cards), features from card script fields (mana cost, types, keywords, abilities), or text embeddings. What happens when a new set ships after the model was trained?
- **How is the state encoded?** Hidden information (opponent hand and library) must not leak into inputs, or the model will cheat in training and be useless in play.
- **Who owns feature extraction?** It has to give identical output in Python and Java. A golden test with fixed inputs and expected outputs would catch drift.
- **Model file packaging:** where do model files live (`forge-gui/res/`?), how are they versioned against the feature set, and what happens when the file and the Java feature code disagree?
- **Fallback:** if the model fails to load, or the native library is missing, does the AI fall back to the current heuristics silently or loudly?
- **How is success measured?** Win rate against the current AI in a fixed number of seeded games, pick agreement with draft rankings, and deck win rate for built decks are all possible. Pick before training.
- **Latency budget on mobile:** how many inference calls does one decision need, and can they be batched?
- **iOS:** is it in scope? If yes, ONNX Runtime narrows to the CocoaPods build and the pure-Java forward pass looks better.

## Likely objections to prepare for

- Design A is the most exciting and the most expensive. It needs a tokenizer, a vocabulary, a large amount of training data, and ONNX Runtime on every platform. It may never beat a tuned linear model on draft picking. Ask what design A can do that C cannot, and for which decision.
- "Several encoders feeding a decision model" can mean very different architectures. If the brainstorm cannot say what flows between the pieces, it is not a design yet.
- A model trained against the current AI learns to beat that AI, not to play well. Self-play can drift into strategies that only work against itself.
- Small models trained on little data overfit to the cards in the training set. The first release will probably be worse than the heuristic AI on some sets.
- Shipping a model file means the model is part of the release. Retraining after each new set is a standing cost.
- Model weights shipped in the repo or APK are binary files that git diffs cannot review.
- Pure-Java inference is simple to ship, but if the model design later needs ONNX Runtime, the Java forward pass is thrown away. Decide the interface (for example `predict(float[]) -> float[]`) so the implementation can change.

## Suggested order for the brainstorm

1. Pick one decision, probably draft picking, and one design, probably C, as a first slice.
2. Define the model interface and the file format.
3. Define feature extraction and the Python/Java golden test.
4. Only then decide whether designs A and B are worth building for the harder decisions.

### Winston draft considerations (added 2026-12-15 from the Winston brainstorm)

The Winston draft design (see `concepts_brief.md` and, once written, `docs/designs/winston-draft.md`) puts a per-seat pile chooser behind a small interface so a model can replace the first heuristic. Things to settle in this ticket's design:

- **The decision is take or pass, for a whole pile.** The input is the visible pile (a list of cards), the seat's pool so far, the deck count and the pile's current size. The output is one number (value of taking against passing), so a model is a scorer that the chooser compares against the expected value of a blind draw. This is a smaller problem than picking one card from a pack.
- **Hidden information.** The AI may see only its own pool and the face-up pile, never the other piles or the real top of the deck.
- **A running quality tracker.** The first heuristic keeps a running estimate of what a good pick is in this pool (for example from the card rankings seen so far, or the average rank of what the seat has taken), because a cube of strong cards makes passing on off-colour cards more reasonable. A model could take that tracker as an input feature, or learn it.
- **Seat count.** Winston runs 2 to 8 seats, so a model must not assume 2. Seats are symmetric except for turn order.
- **Training data.** The headless Winston engine (events, fixed seed) can play many AI-only drafts quickly for self-play. Measure by pool quality, such as the sum of card rankings or the win rate of the built decks.
- **Interface.** Keep `PileChooser`-style calls (`decide(pile, pool, tracker) -> take or pass`) free of any Forge UI types so the implementation can change between Java weights and an ONNX model.

## Status

Not started. The Winston seam exists (`docs/designs/winston-draft.md`): `PileChooser` decides take or pass from a `PileView`, a `PickTracker` and the seat's pool, and `HeuristicPileChooser` is the baseline to beat.
