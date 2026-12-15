# Ticket 15: AI training and plug-in infrastructure

Run `/egm:egm-brainstorm` with the following concept. This ticket is the shared infrastructure only. The models are separate tickets: [17 draft AI models](17-draft-ai-models.md), [18 deck-building AI models](18-deck-building-ai-models.md) and [19 duel AI models](19-duel-ai-models.md). Do this ticket first. It touches the same AI classes as tickets 03 and 07, so read those if they are done. Read tickets 17 to 19 to see what they will need from this one.

## Concept

Forge's draft AI is easy to beat and its deck building is predictable. The duel AI is fairly competitive outside drafts. I want to train models for drafting, deck building and dueling, load them in Forge, and let players choose them in settings. Before any model is built, I want a finished baseline for the parts they share, so each model ticket starts from solid infrastructure:

1. **Training data.** One protobuf schema. A header message followed by length-delimited event records for draft, deck and duel events, game and gauntlet results, and predicted versus real deck results. Static data (cards, sets) is referenced by name plus a card-script hash, not by per-game IDs. It must grow without breaking old files, and old data must be migratable. Human games can be logged, opt-in and local only.
2. **Training environment.** A headless Java service (no UI) that Python drives over gRPC. It runs staged jobs: drafters' pools go to a fixed deck builder, and the decks are played by a fixed duel AI in a gauntlet (decks from the same pool play each other). A deck-win-predictor model, improved over time and checked against real gauntlets, can replace most game simulation when training drafters and deck builders. This ticket provides the environment only. Each model ticket brings its own training algorithm.
3. **Plug-in.** One AI per decision family (draft, deck building, duel), chosen in settings. Model files live in `res/`. If a model file's version does not match the code, show an error with both versions ("have version N, expected version M") and fall back to the current AI for that family. The same plug-in interface also has a gRPC-backed remote controller that training uses. The current AI stays. Adventure mode defaults to the current AI and is configurable.

## What I already decided

- This is infrastructure only. Draft first, then deck building, then duel.
- One AI per decision family. Not one bundled "profile".
- Models live in `res/`. A version mismatch shows an error and falls back to the current AI.
- The log is protobuf, one schema wrapping the events, with static data by reference.
- Python reaches the headless Java service over gRPC.
- Training uses staged runners with frozen upstream models. Drafts go to a fixed deck builder (the current one, or a trained one). Deck builds go to the best duel AI.
- A deck-win predictor evaluates decks, never changes unless retrained, and is improved continuously. As it improves it replaces simulation when training the deck builder and the drafter.
- The infrastructure has no training algorithm.
- Human-game logging is opt-in and local.
- Headless games are fast enough that speed is not a design constraint. This is an assumption and has not been measured.

## Findings from the first review (verified in the code, 2026-12-15)

Reviewers read the worktree, not the main checkout. Re-check anything about Winston.

### What is missing today

- **Draft seam.** `BoosterDraft.createAIPlayer` hard-codes `new LimitedPlayerAI` (or `CommanderLimitedPlayerAI`). `computerChoose` assumes seat 0 is the human. Several places cast every seat to `LimitedPlayerAI`, and `BoosterDraftHost` tests `instanceof LimitedPlayerAI` four times. `BoosterDraftAI` has no constructor call site and is only the superclass of `WinstonDraftAI`. `WinstonDraft` hard-codes two seats and `new WinstonDraftAI()`, and its AI is one line of logic. The `PileChooser`, `PickTracker`, `HeuristicPileChooser` and `winston-draft-weights.json` named in older text may only exist in the main checkout.
- **Deck-building seam.** `LimitedPlayerAI.buildDeck` calls `new BoosterDeckBuilder` directly. Sealed, Commander and themed decks have separate builders and no shared pool-in, deck-out interface. `LimitedDeckBuilder` throws "decksize not 40", which blocks 60+ and 100-card decks.
- **Duel seam.** `LobbyPlayerAi.createControllerFor` always builds `PlayerControllerAi`. The AI profile (`.ai` files in `forge-gui/res/ai`) is one global preference (`FPref.UI_CURRENT_AI_PROFILE`) and only tunes properties. `AIOption` has only `USE_HYBRID_SIMULATION` and `USE_FULL_SIMULATION`. `GameCopier` and `GameSimulator` construct `PlayerControllerAi` directly, so a plugged-in controller never reaches simulation or rollout opponents. Adventure picks its AI in `DuelScene.selectAI`.
- **No headless draft, deck or gauntlet runner.** `SimulateMatch` is a static command-line tool in the Swing desktop module. `simulateOffthreadGame` is a stub. The existing gauntlet code (`CSubmenuGauntlet*`, `GauntletWinLoseController`) is tied to the UI.
- **No decision-boundary logging hook.** `Game`'s event bus carries UI events. `IDraftLog` is text only. `LimitedPlayer.draftCard` is the one point every draft pick passes through. For duels a `PlayerController` decorator is the likely hook.
- **No protobuf, gRPC or card-script hash** anywhere in the Maven build.
- **Headless AI differs from desktop AI.** `HostedMatch` applies preferences (flat Monte Carlo is on by default in preferences) that `SimulateMatch` skips. A headless gauntlet plays a weaker AI than the desktop client unless one resolver serves both.

### Module layout

`forge-ai` depends only on `forge-core` and `forge-game`. Draft and deck classes live in `forge-gui`. Duel classes live in `forge-ai` and `forge-game`. The reviewers' shape:

- A leaf module with no Forge dependencies for the model-file contract (header, version types, masked candidate call, backend discovery). Typed adapters per family sit on top: a duel provider in `forge-ai`, draft and deck providers in `forge-gui`.
- A schema and logging leaf module with the `.proto` files and `protobuf-javalite`.
- A desktop-only module for gRPC and the headless runner, possibly behind a Maven profile as `forge-gui-ios` already is. The runner leaves `forge-gui-desktop`.
- A Python tree (`ml/`, own `pyproject.toml`) outside the reactor, sharing the `.proto` files. `huig_finetune_winston.py` is a Maven launcher and `pyproject.toml` lists only `httpx`, so neither is reusable training code.
- A CI job that builds Android and iOS without the training module and checks that gRPC and full protobuf are not on their classpaths.

### The plug-in needs more than "one AI per family"

- Experiments need mixed seats. Ticket 17's measurement puts half the seats on the model and half on the ranker. A league needs mixed controllers. A global setting cannot express this. Proposal: resolve by (family, seat slot). The global setting fills the default slot, Adventure's default is another default value, and the headless runner overrides per seat. One resolver serves `HostedMatch` and `SimulateMatch`.
- "Decision family" is undefined: are 1v1, 2v2 and free-for-all one family or three? Can the model and the current AI mix inside one family? How does a network game behave (host only, or every client)?
- `PlayerController` has about 113 abstract and 151 public methods. A duel plug-in needs a delegating wrapper that overrides a named subset and forwards the rest, and a data catalogue of decision shapes with a CI check that every method is listed. A build-time generator is safer than `java.lang.reflect.Proxy` on Android and RoboVM. Draft and deck decisions are small.
- The model-file call shape. A plain `predict(float[]) -> float[]` cannot carry masks, a variable number of candidates or sequential decisions. The interface needs to.

### Failure, fallback and versions

- Silent fallback corrupts experiments. A fallback must be a recorded event. Proposal: headless runs default to strict mode, where any fallback or timeout invalidates the game and sends it to quarantine. Players get lenient mode. One resolver, one strictness flag.
- "Have N, expected M" needs an axis (log schema, model file format, feature and vocabulary version, card-script hash set, plug-in interface). It also needs: integer or hash, whether a newer model is rejected too, where N and M live, the error text, how often it shows (once per load, not per decision), fallback granularity (decision, game or family), mid-game failure behaviour, and how unknown or newer-build preference values behave.
- The remote controller blocks the game thread, and Python can exceed the 5 s AI watchdog. Draft and deck decisions run with no timeout. Needed: request IDs, deadlines, a heartbeat or lease, a decision outcome (`chosen`, `timeout_fallback`, `exception`, `model_unavailable`, `version_mismatch_fallback`, `remote_error`), a defined result on disconnect, and truncated games marked invalid and never counted as losses. The watchdog is now cooperative and returns partial results, but the pass-priority fallback remains and is not logged.
- There are two call directions that are both called "gRPC": Python drives Java through `Reset` and `Step`, and Forge calls out to Python when a remote controller needs a decision. Both need diagrams, plus how multi-seat games map to agents.

### Determinism and paired seeds

- `MyRandom` is an inheritable thread-local with a counting wrapper. What remains: one stream feeds shuffles, AI sampling and cosmetics; the first divergent AI draw shifts every later draw; `FlatMonteCarloPicker` takes its base seed from the game stream; constructing AI players draws avatar and sleeve indices from it; and draft code has unseeded `Collections.shuffle` calls (`LimitedPlayerAI`, `LimitedPlayer`, `BoosterDraft`).
- Paired seeds therefore give equal starting conditions only (packs, shuffles, opening hands), not equal play. Use named streams derived from (game seed, purpose, seat, index), fix the draft shuffles, and add a same-seed-twice test that compares logs byte for byte with timeouts and flat Monte Carlo off, and a test that two runs differing in one seat's plug-in show identical shuffles.
- One JVM per worker gives crash isolation and avoids shared statics (`FModel`, `FlatMonteCarloStats`, `AITimeoutTracker`). `FModel.initialize` reads the user's real preferences and needs a headless initialiser, with a smoke test of N games in one JVM against N separate JVMs.

### Speed

"Speed is not a concern" conflicts with the workload: a gauntlet reward costs dozens of games per deck, and AI wall-clock budgets make results depend on machine load. One illustrative, unmeasured guess is about 1.5 decks per hour per core. Recommended: a headless profile with a fixed work budget (fixed rollout count) instead of wall-clock expiry, with wall-clock as a last-resort kill that invalidates the game, and a measured games-per-hour figure before model tickets set their sizes.

### Schema

- **Card keys.** No script hash exists. A hash of raw script bytes changes on any edit and splits every log. Proposal: (canonical name, face index) plus a separate content hash for staleness, computed lazily and cached at `FModel` start. Define keys for tokens and split cards, and what a hash mismatch does (reject, or tag stale).
- **Objects inside a game.** Name references cannot cover tokens and copies. Use dictionary records defined before first use and per-game scoped IDs.
- **Evolution rules.** A version field in the header, field numbers never reused, unknown fields and enum values handled, a `oneof` envelope with skip-and-count for unknown variants, and golden old-format files parsed in CI. Protobuf tolerates added fields already, so decide whether "migration" means a rewriter or only that old readers keep working.
- **Crash safety.** A log cut mid-record must be readable up to the last full record (CRC or an end-of-game marker). Define compression, rotation, naming, size caps and sharding.
- **Header.** Schema version, git SHA, card database hash, seed and stream IDs, duel AI configuration (profile, `AIOption`, flat Monte Carlo, `AI_TIMEOUT`), plug-in and model identifiers with hashes, predictor version, and which families fell back and why.
- **Results.** One enum (`WIN | LOSS | DRAW | SIM_TIMEOUT | ERROR`), a unit (game, match or deck), placements for 2v2 and free-for-all, built from `GameOutcome`. Use `seat`, `team` and `num_seats`. Avoid "opponent".
- **Not a replay.** `GameCopier` cannot restore from logs and `EXPERIMENTAL_RESTORE_SNAPSHOT` defaults to false. Replay-by-seed (deck lists, seed, engine SHA, forced choices) is an optional audit tool valid for one engine build. Training must not depend on it.
- **Cost.** Per-decision duel state is large. Bounded async writer (block for training, drop and count for humans), segmented files, skip forced single-choice decisions, a storage budget per game per family, and a test that logging on or off does not change the game.
- **Keep the log and the wire separate.** A small shared `.proto` of primitives (card reference, choice id, outcome enum, version stamp), with separate version numbers.

### Hidden information

Duel logs and the duel RPC can leak hidden zones. Draft exposure is smaller but real (`LimitedPlayer.getAllPlayers()` exposes other seats). Build observations only from a per-seat view object made in one tested place, never from `Game`, with a CI test that changes hidden data and checks for identical serialised bytes.

### Human-game logging

Needs: a preference key (default off), a per-platform path, a size cap and rotation, disk-full behaviour, a consent record and indicator, a delete and export rule, whether network games log (host only, or none), and a `source` field (`ai_headless`, `human_local`, `human_import`). Mobile defaults off. Human logs are a small calibration and test set, not bulk data.

### Reward model and gauntlets

- The deck-win predictor is a model. The infrastructure keeps the gauntlet runner, a `DeckStrengthEstimator` interface and the predicted-versus-real record (tagged with predictor version, joined to the real result). Its training and calibration belong in ticket 18.
- Reward hacking controls: a held-out audit set of decks drawn independently of the policy (random, human, old checkpoints), rollback to real-gauntlet reward when correlation falls, an adaptive audit rate, an ensemble-disagreement penalty, and paired seeds for variance. "Continuously improved" and "checked" need a metric, threshold, cadence, sample size and a failure response.
- "Frozen" means content-addressed (model id plus hash). Record upstream hashes in a manifest and refuse to run on a mismatch. Decide whether the current heuristic AI counts as a legal frozen upstream. Tickets 17 and 18 each freeze the other, which can co-adapt. Mitigate with a small fixed set of upstream opponents, alternating rounds, and memoised gauntlet results keyed by (deck hash, opponent hash, duel artifact hash, seeds).
- "Gauntlet" also names a player mode in ticket 16. Rename the training meaning or say it is separate. Define format, game count and its meaning in a 4-player pod.
- Draft is about 45 sequential picks, a deck build is one step with delayed reward, a duel is hundreds of decisions. Build the shared parts (seeds, results, gauntlet) once and keep the duel environment out of the first delivery.
- Reusable: `TournamentBracket`, `TournamentRoundRobin`, `TournamentSwiss`. One reviewer suggests the league is a Python script over a results table.
- The gRPC contract needs: the service definition (one service or three), the observation format and mask shape, how multi-step and lazily generated candidate lists map onto `Step`, how a game is created (decks, seats, seed, per-seat plug-in), episode termination, and an API version in the handshake. Decide who owns feature extraction. A name plus hash reference implies Python re-derives card features, which conflicts with "Java is the only extractor".

### Reviewer disagreements

- **Duel remote controller.** One reviewer says cut it and keep gRPC to draft and deck calls. Three keep it with limits. Middle path: draft and deck first, duel later with a defined subset.
- **Mobile scope.** One reviewer would cut mobile from the first slice. Others require at least the plug-in interface and the mismatch path on mobile.
- **Reward model placement.** Training in ticket 18, controls and records here.

## Questions to drill into

- Resolve by (family, seat slot) or keep a global setting? What is a "family"?
- Module layout. Is protobuf allowed on mobile? Licences and size of gRPC and Netty. Where does generated code live? A size ceiling for model files in `res/`. How does a stale model file in an Android or iOS asset get replaced?
- The version axis for "have N, expected M" and the fallback granularity.
- Strict versus lenient mode, and the remote-controller timeout and failure protocol.
- The card key, the hash and what migration means.
- The seeding design (named streams, draft shuffle fix, one JVM per worker).
- Will you accept a fixed-work-budget headless profile in place of wall-clock budgets, and a measured games-per-hour figure?
- The gauntlet format and rename, the frozen-upstream rule (can the current AI be one?), and the predictor audit controls.
- The 15a, 15b, 15c split below, and whether mobile deliverables are in the first slice.
- Human-logging details.

## Likely objections to prepare for

- This is three projects in one ticket. The proposed split:
  - **15a:** schema, writer, plug-in setting and fallback.
  - **15b:** headless draft, deck and gauntlet loop, with determinism.
  - **15c:** gRPC, league and reward-model records, deferred until a model ticket needs them.
- Training against a learned predictor finds decks the predictor overrates. Needs a real gauntlet in the loop.
- A pure-Java reference model per family (a tiny linear model or MLP) would test the loader, header, mismatch error, fallback and settings on every platform without ONNX. Without one, the plug-in is untested until ticket 17 lands.
- Drafters and deck builders trained against the current duel AI learn which decks that AI pilots well.
- Model weights in `res/` are binary files git diffs cannot review. Needs a manifest with hashes and an evaluation report, and a decision between the repo, git-LFS and a release asset.
- "The draft AI is easily beaten and the duel AI is competitive" is unmeasured. A baseline is needed before any model can claim to be better.

## Suggested order

Schema and logger; plug-in interfaces, registry and fallback; headless runner with determinism; gRPC; gauntlet and reward records; league; duel remote controller.

## Starting points in the code

- `forge-gui/src/main/java/forge/gamemodes/limited/`: `BoosterDraft`, `BoosterDraftAI`, `LimitedPlayerAI`, `LimitedPlayer`, `WinstonDraft`, `WinstonDraftAI`, `LimitedDeckBuilder`, `CardRanker`, `DraftRankCache`, `IDraftLog`.
- `forge-gui/src/main/java/forge/gamemodes/net/draft/BoosterDraftHost.java`.
- `forge-ai/src/main/java/forge/ai/`: `LobbyPlayerAi`, `AiController`, `PlayerControllerAi`, `simulation/` (`GameCopier`, `GameSimulator`, `FlatMonteCarloPicker`).
- `forge-game/src/main/java/forge/game/player/PlayerController.java`, `Game.java`.
- `forge-gui-desktop/src/main/java/forge/view/SimulateMatch.java` (headless runner today).
- `forge-core/src/main/java/forge/util/MyRandom.java`.
- `forge-gui/src/main/java/forge/gamemodes/gauntlet/`, `forge-gui/.../GamePlayerUtil.java`, `HostedMatch`, and Adventure's `DuelScene.selectAI` in `forge-gui-mobile`.
- `forge-gui-android/proguard.cfg`, root `pom.xml`.
- `huig_finetune_winston.py`, `huig_network_docs/08-winston-draft-ai.md`, `main.py`, `pyproject.toml`: main checkout only.
- `forge-lda` is unrelated (a topic model for deck themes). Do not use it.

## Status

Brainstormed once in a separate workspace on 2026-12-15. The first session covered a duel-focused scope, then this infrastructure scope. The duel findings from the first scope are in ticket 19. Not yet designed. No `docs/designs/` file exists for this ticket.
