# Ticket 15: AI training and plug-in infrastructure

Status: brainstormed twice (2026-12-15 and 2026-12-16). Not yet designed. Next step is `/egm:egm-draft` on this ticket, which writes `docs/designs/ai-training-infrastructure.md`.

This ticket is the shared infrastructure only. The models are separate tickets: [17 draft AI models](17-draft-ai-models.md), [18 deck-building AI models](18-deck-building-ai-models.md) and [19 duel AI models](19-duel-ai-models.md). Those tickets should be about the AI, not app plumbing, so they can be worked and iterated in parallel with minimal product changes.

Related tickets made from this brainstorm:

- [20 Draft seat seam](20-draft-seat-seam.md). Work ticket, done first, by a separate agent.
- [21 Training determinism](21-training-determinism.md). Nice to have.
- [22 Headless throughput](22-headless-throughput.md). Deferred.

Each item below is marked **Decided** (the author said so), **Proposed** (a reviewer recommended it, not yet confirmed) or **Open**.

## Concept

Forge's draft AI is easy to beat and its deck building is predictable. The duel AI is fairly competitive outside drafts. The author wants to train models for drafting, deck building and dueling, load them in Forge, and let players choose them in settings. Before any model is built, the parts they share need a finished baseline:

1. **Training data.** One protobuf schema: a header, then length-delimited event records for draft, deck and duel events, results, and predicted versus real deck results. Static data is referenced by name, not by per-game IDs. It must grow without breaking old files. Human-game logging is opt-in and local.
2. **Headless service.** A Java service with no UI that Python drives over gRPC. It runs staged jobs: drafters' pools go to a fixed deck builder, and the decks are played by a fixed duel AI in an evaluation pod (decks from the same pool play each other).
3. **Plug-in.** One AI per decision family (draft, deck, duel), resolved per seat, chosen in settings. The same interface has a gRPC-backed remote seat that training uses. The current AI stays. Adventure mode defaults to the current AI and is configurable.

## Decided

- Infrastructure only. No training algorithm. Each model ticket brings its own.
- All of 15a, 15b and 15c go in one design. The work reaches upstream as cherry-picked diffs, not whole branches, so PR size is not a constraint. The author knows the upstream risk.
- Order: draft, then deck building, then duel. In practice the draft loop comes first.
- Phasing: Python designs the models first, against Java-provided data and events. Later, once an architecture is settled, it is plugged into the apps. Until then, gRPC remote-controls agents inside the Java process.
- Java does the feature extraction and provides the data and events.
- gRPC is for the headless service only. The plug-in interface and the log schema ship in the apps, so protobuf reaching mobile and dependencies cascading are accepted.
- Ticket 15 ships no model loader, but the design must leave room for one (CPU ONNX is an option).
- Mixed seats are required. The current AI must work in non-zero draft seats (ticket 20). Python decides how games are set up and which seat gets which AI.
- A training run that falls back to the current AI crashes. Players get a lenient fallback and a version-mismatch error ("have version N, expected version M") and the current AI.
- Models live in `res/`.
- The log is protobuf, one schema wrapping the events, static data by reference.
- A deck-win predictor evaluates decks and does not change unless retrained. As it improves it replaces simulation when training the deck builder and drafter.
- Human-game logging is opt-in and local.
- Determinism is nice to have and is ticket 21.
- No model-quality baseline is required. Speed is not a design constraint (ticket 22). Ticket 15 may run one short smoke measurement, nothing more.

## Proposed (confirm before drafting)

Items 1 to 3 change a decision above or add to it.

1. **Card key.** Key cards by (canonical name, face index), not by a hash of the script. A hash of raw script bytes changes on any edit and splits every log. A separate content hash serves as a staleness tag, computed lazily and cached at `FModel` start. A stale hash tags the record instead of rejecting it. Each dataset ships a card-snapshot file (key, content hash, features), named in the header.
2. **Reference model.** Ship a small pure-Java reference model for draft, so the header, version check, mismatch error, fallback and settings are tested on every platform before ticket 17 lands. No ONNX code and no new dependency. Without it the "no loader" plug-in path has nothing to load. One reviewer would defer the whole mismatch path instead.
3. **Minimal throughput check.** One short smoke measurement of games per hour when the runner first works. No gate, no long test, no tuning.
4. **gRPC direction.** A pull model: Python steps the environment, and a remote seat is just the pending decision. Needs a handshake with an API version, request IDs, per-decision deadlines, a lease or heartbeat, and a defined result on disconnect. A truncated game is invalid and never counts as a loss. Draft and deck messages are stable. Duel messages are an experimental package with their own version.
5. **Batch front end first.** The headless runner is a library with two thin front ends: a batch command line that writes log files (the first runnable slice), and gRPC. Python can start on logs before gRPC exists.
6. **Strict mode.** One recorded outcome per decision (`chosen`, `timeout_fallback`, `exception`, `model_unavailable`, `version_mismatch_fallback`, `remote_error`) and one flag. Strict means abort the game, mark it invalid, and fail the run summary if any fallback count is non-zero. The Python caller sets the flag, default strict. Players get lenient fallback with a logged event.
7. **Resolver.** Key is (family, game type, seat slot). Precedence: headless override, then context default (Adventure), then global setting. It extends the per-player profile `LobbyPlayerAi` already has, not a second system. An unsupported shape returns the current AI and logs a typed event. The resolved assignment per seat goes in the header. Families: draft (booster, Winston, Commander), deck (limited builders), duel (1v1 first; 2v2 and free-for-all use the current AI).
8. **Mismatch axis.** Two integers: model-file format version and feature version. Shown once per load. Fallback is per family. A newer model is rejected the same as an older one. Unknown or newer-build preference values fall back to the current AI and never crash. Mid-game failure is an invalid game in strict mode and a per-decision fallback in lenient mode.
9. **Frozen upstream.** "Frozen" means content-addressed (model id plus hash), recorded in a manifest, refused on mismatch. The current heuristic AI counts as a legal frozen upstream. Default: the current deck builder is frozen when training the drafter, so 17 does not wait for 18.
10. **Determinism split.** Draft shuffle fixes, named streams and the seed in the header stay in 15. Everything else is ticket 21.
11. **Network drafts.** Model seats only on the host, or off in the first slice. Network games are not logged.
12. **Naming.** Call the training "gauntlet" an **evaluation pod** in the schema, API and tickets. "Gauntlet" is a player mode in ticket 16.

## Design constraints from the reviews

### Seat seam (ticket 20)

The first diff, done by a separate agent before the rest. `BoosterDraft`, `LimitedPlayer` and `BoosterDraftHost` assume seat 0 is the human, so this is a refactor of live draft and network-draft code. See ticket 20.

### Headless AI must match the desktop AI (verified)

`HostedMatch` (about lines 201 to 206) applies `AI_TIMEOUT`, flat Monte Carlo, and the max (desktop) or lite (mobile) variant. `SimulateMatch` skips these. Training would then reward play against an opponent players never face. `FModel.initialize` also reads the user's real preferences.

- Lift that block into one shared "apply match AI preferences" method that both entry points call.
- Add a headless initialiser that ignores user preferences.
- Test that headless and desktop resolve the same default AI configuration. Record the AI configuration and platform in the log header.
- `SimulateMatch` already supports seed (`-s`), flat Monte Carlo (`-mc`), a per-seat AI profile (`-a`) and tournaments (`-t`, through `TournamentBracket`, `TournamentRoundRobin`, `TournamentSwiss`). Reuse them.

### Observation and candidate shape

A flat `float[]` cannot carry variable candidate counts, masks, double picks, Winston take or pass, or deck building. The shared call is a candidate list: per-candidate features, a legality mask, a pool and context vector, a decision-kind enum and a feature-vocabulary version. Java emits a versioned card-feature table once, keyed by (canonical name, face index), plus a per-seat view with named fields. Python joins on the key and never parses scripts. A golden test checks the Java and Python encodings agree.

### Hidden information

Draft logs and the duel remote seat can leak other seats' hidden data (`LimitedPlayer.getAllPlayers()` exposes them). A leak silently inflates trained-model strength. Build observations only from a per-seat view object made in one tested place, never from `Game`. CI test: change hidden data and check the serialised bytes are identical. Do this for draft in the first slice.

### Schema evolution

- Header: schema version, git SHA, card-snapshot id, seed and stream IDs, AI configuration, platform, per-seat plug-in and model identifiers with hashes, predictor version, and which families fell back and why.
- Field numbers are never reused. Unknown fields and enum values are skipped and counted. A `oneof` envelope with skip-and-count for unknown variants. Golden old-format files are parsed in CI.
- "Migratable" means old readers keep working. An offline rewriter is built only when a real old file needs one.
- Crash safety: a log cut mid-record is readable up to the last full record (CRC or an end-of-game marker). Define compression, rotation, naming, size caps and sharding.
- In-game objects (tokens, copies) use dictionary records defined before first use, with per-game IDs.
- Results: one enum (`WIN | LOSS | DRAW | SIM_TIMEOUT | ERROR`), a unit (game, match or deck), placements for 2v2 and free-for-all, built from `GameOutcome`. Use `seat`, `team` and `num_seats`, not "opponent".
- The log and the wire have separate version numbers and share a small primitives `.proto` (card reference, choice id, outcome enum, version stamp).
- Logging must not change the game. Test that it is the same with logging on or off. Skip forced single-choice decisions and set a storage budget per game per family.
- This is not a replay format. `GameCopier` cannot restore from logs. Training must not depend on replay.

### Module layout

`forge-ai` depends only on `forge-core` and `forge-game`. Draft and deck classes live in `forge-gui`.

- A leaf contract module with no Forge dependencies (header, version types, masked candidate call). Typed adapters sit on top: duel provider in `forge-ai`, draft and deck providers in `forge-gui`.
- A schema module with the `.proto` files and `protobuf-javalite` only.
- A desktop-only module for gRPC and the headless runner, behind a Maven profile as `forge-gui-ios` already is. The runner leaves `forge-gui-desktop`.
- A Python tree (`ml/`, own `pyproject.toml`) outside the reactor, sharing the `.proto` files.
- CI builds Android and iOS without the training module and checks the resolved dependency trees for gRPC and full protobuf. Run it with the iOS profile, since a profile-only module is skipped by default.
- Open: where generated code lives, how `protoc` runs on macOS and CI, the licence and size of gRPC and Netty, `proguard.cfg` keep rules.

### Duel

`PlayerController` has roughly 110 abstract and 150 public methods. A duel plug-in needs a delegating wrapper that overrides a named subset and forwards the rest. A build-time generator is safer than `java.lang.reflect.Proxy` on Android and RoboVM. `PlayerControllerAi` is constructed in `LobbyPlayerAi.createControllerFor` and `GameSimulator` (not `GameCopier`). Other hand-off points: `AvailableActions`, `PlayerControllerHuman`, `InputPayMana`, `FServerManager`. The duel contract is provisional until ticket 19 starts. Ticket 15 keeps only the generic wrapper mechanism and the experimental proto package. The decision table belongs to 19.

### Failure and remote calls

The remote seat blocks the game thread. The 5 s duel watchdog passes priority and does not log it today, and draft and deck decisions have no timeout. Both the watchdog fallback and every remote timeout must become recorded events. Draw both call directions in the design: Python calls Java (`CreateGame`, `Step`, results), and a remote seat waits for Python's answer.

### Evaluation pod and predictor

- Ticket 15 keeps the evaluation-pod runner, the `DeckStrengthEstimator` interface (optional) and the predicted-versus-real record fields, tagged with predictor version and joined to the real result. Ticket 18 owns the predictor's training, calibration and audit controls (held-out audit set, rollback rule, audit rate, metric, threshold, cadence).
- The runner wraps `AbstractTournament` and `TournamentRoundRobin`. The league is probably a Python script over a results table. Decide an owner so 17 and 19 do not both build one.
- Tickets 17 and 18 freeze each other and can co-adapt. Mitigate with a small fixed set of upstream opponents and alternating rounds. The design is parallel, the training is serial.

### Human-game logging

Preference key (default off), per-platform path, size cap and rotation, disk-full behaviour that never touches the game, a bounded async writer (drop and count for humans, block for training), a visible indicator, a delete and export rule, and a `source` field (`ai_headless`, `human_local`, `human_import`). Mobile off by default. The consent and export UI wait for a later ticket.

### Model weights

Binary files that git diffs cannot review. Needs a manifest with hashes and an evaluation report, and a decision between the repo, git-LFS and a release asset, with a size ceiling. A stale model in an Android or iOS asset needs a replacement path.

## Staging

1. **Stage 0.** Ticket 20 (draft seat seam), done first by a separate agent. Fix stale text in tickets 17 to 19 (see below).
2. **Stage 1, 15a.** Schema module, header, draft pick and result records, crash-safe writer, evolution rules with golden files, card key and snapshot, per-seat view and hidden-information test, plug-in envelope, resolver, shared match-AI preference method, outcome enum and strictness flag, draft reference model (if accepted), settings entry and mismatch error (interface on mobile too), human-log `source` field and bounded writer.
3. **Stage 2, 15b.** Headless initialiser, desktop-only runner library, seeded draft shuffles and named streams, deck-build stage using the current builder, evaluation-pod stage, batch front end, one smoke throughput run.
4. **Stage 3, 15c.** gRPC service for draft and deck, pull model, handshake, request IDs, deadlines, disconnect rule, a Python client that picks random legal candidates, CI dependency-tree check. Duel stays an interface and constraints stub, with a trigger: "ticket 17 needs a remote call" or "ticket 19 starts".
5. **Deferred.** Predictor training and audit (18), league, duel decision table and determinism (19, 21), consent and export UI, ONNX backend, throughput work (22).

Give each sub-part its own status line in the design so a half-finished 15 is not read as done.

```mermaid
flowchart TD
    T20[Ticket 20: draft seat seam] --> A[15a: schema, resolver, envelope, reference model]
    T20 --> B[15b: headless runner, batch front end]
    A --> B
    A --> C[15c: gRPC draft and deck, duel stub]
    B --> C
    A --> T17[Ticket 17 draft models]
    B --> T17
    A --> T18[Ticket 18 deck models]
    B --> T18
    C --> T19[Ticket 19 duel models]
```

## Open questions

1. Accept the draft reference model and the (name, face index) card key (Proposed 1 and 2)?
2. Generalise the draft classes in place or extract a pure draft engine? (ticket 20 prefers in place)
3. Weights location and size ceiling.
4. Error wording and where players see it.
5. Evaluation-pod format and game count, and what it means in a 4-player pod.
6. Which `PlayerController` subset the duel stub exposes (ticket 19).
7. Does human logging cover Winston and Commander draft?

## Stale text to fix in other tickets

- The first review said the Winston classes may only be in the main checkout. They are in this tree: `forge.gamemodes.limited.winston` (`WinstonGame`, `WinstonRunner`, `WinstonSession`, `PileChooser`, `HeuristicPileChooser`, `PickTracker`, `PileView`). `WinstonDraft` and `WinstonDraftAI` do not exist. `BoosterDraftAI` is standalone with no subclass or call site.
- The real chooser signature is `boolean take(PileView, List<PaperCard>, PickTracker)`. Ticket 17 says `decide(pile, pool, tracker)`.
- `WinstonRunner` is built around a human seat. An AI-only Winston run drives `WinstonGame` directly. "Headless Winston engine" in ticket 17 is true of `WinstonGame`.
- `AiPlayDecision` (named in ticket 18) is a play-decision enum, not a deck-building helper. The deck builders are `BoosterDeckBuilder`, `SealedDeckBuilder`, `ArchetypeDeckBuilder`, `CardThemedCommanderDeckBuilder`, `CardThemedConquestDeckBuilder` and `CommanderDraftDeckBuilder`. `LimitedDeckBuilder` throws "decksize not 40", which blocks 60 and 100-card decks.
- Ticket 03 no longer exists. Tickets 17 to 19 should say "needs 15's stage 1 and 2" instead of "do 15 first".

## Starting points in the code

- `forge-gui/src/main/java/forge/gamemodes/limited/`: `BoosterDraft`, `LimitedPlayerAI`, `LimitedPlayer`, `LimitedDeckBuilder`, `BoosterDeckBuilder`, `CardRanker`, `DraftRankCache`, `IDraftLog`, and `winston/`.
- `forge-gui/src/main/java/forge/gamemodes/net/draft/BoosterDraftHost.java`.
- `forge-ai/src/main/java/forge/ai/`: `LobbyPlayerAi`, `AiController`, `PlayerControllerAi`, `simulation/` (`GameCopier`, `GameSimulator`, `FlatMonteCarloPicker`).
- `forge-game/src/main/java/forge/game/player/PlayerController.java`, `Game.java`.
- `forge-gui-desktop/src/main/java/forge/view/SimulateMatch.java` (headless runner today).
- `forge-core/src/main/java/forge/util/MyRandom.java`.
- `forge-gui/src/main/java/forge/gamemodes/gauntlet/`, `HostedMatch`, and Adventure's `DuelScene.selectAI` in `forge-gui-mobile`.
- `forge-gui-android/proguard.cfg`, root `pom.xml`.
- `forge-lda` is unrelated (a topic model for deck themes).
