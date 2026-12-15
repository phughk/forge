# Ticket 19: Trained duel AI models (1v1, 2v2 and 4-player free-for-all)

Run `/egm:egm-brainstorm` with the following concept. This ticket depends on ticket 15 (shared infrastructure) and is lower priority than tickets 17 and 18. The author's view is that the current duel AI is fairly competitive outside of drafts, but it plays complex boards badly and slowly, and builds and pilots decks in a predictable way. Read tickets 15, 17, 18 and 16 first.

## Concept

Trained models that play games faster than the current simulation-based AI, scale with the number of cards and players on the table, adapt to different decks and play styles, and have a difficulty setting. Three game types:

1. **1v1.** The first target.
2. **2v2** (Two-Headed Giant, see ticket 16).
3. **4-player free-for-all.** Until this works, a game with more than two players uses the current AI by default, and must not fail.

## Design direction from the first brainstorm (2026-12-15, duel-focused)

- The model scores the choices the engine already offers, in one forward pass per decision. It does not emit free-form tokens. This avoids illegal actions and the cost of generating tokens one at a time.
- A static card encoder (from card script fields, computed once at load) plus a runtime encoder for object and zone state (counters, tapped, attached, controller, zone) and a shared decision head. Identical tokens may be merged into one entry with a count. Whether attention or pooling is used depends on the runtime backend: plain Java handles linear layers, normalisation, pooling and softmax, and ONNX Runtime is needed for attention.
- Training starts from logged games of the current AI (imitation), uses the current AI's search results as teacher labels, and then uses reinforcement learning in a league with paired seeds.
- The hybrid alternative is open: the model ranks the choices and the existing search looks only at the top few. It keeps lookahead and a fallback, and it is a different design from replacing the search.

## Findings from the first review that this ticket must answer

- **Decision table.** `PlayerController` has roughly 110 to 150 decision methods in many shapes (pick one, pick N of M, yes/no, numbers, combat declarations, targets written into the spell ability). One row per method: model decides, current AI keeps it, or out of scope. Rule for splitting multi-picks. Rule for mixing control inside one decision. A reasonable first set is spell choice, attackers and blockers, and mulligan.
- **Speed is unproven.** The author believes the branching in the current AI's simulation is the bottleneck and has declined to profile. A code comment in `GameCopier` says card re-creation is the vast majority of copy cost. Full simulation is opt-in (`USE_FULL_SIMULATION`), and the default AI mode was not checked. The success target should be win rate at equal wall time per decision.
- **Teacher noise.** The current AI's search uses wall-clock budgets and random sampling of hidden cards. Labels must use fixed rollout counts and log per-candidate scores.
- **Rollouts cannot start from JSON logs,** because `GameCopier` copies only live games, and has known gaps. Labels are generated live during headless games. `GameSimulator` hard-codes two players.
- **Hidden information.** One tested visibility function, and a CI test that changes hidden cards without changing the encoder output.
- **Timeouts.** The 5 s watchdog silently passes priority. Logged choices may be fallbacks.
- **Multiplayer.** Whether certainty-based per-player choice means anything is undefined. A model for more than two players needs its own design, for example pairwise views of each opponent with a shared two-player encoder.

## Questions to drill into

- Which game type and decision set come first, and what number counts as success against the current AI at equal time?
- Is the hybrid design worth weighing against full replacement?
- What does the difficulty slider change: sampling temperature, an older checkpoint, a blend with the current AI, or search width?
- How is style variety defined and measured?
- Which backend does the first slice need, and does iOS have a duel model?

## Status

Not started. Waiting for the infrastructure design in ticket 15.

## Background from the original ticket 15

Runtime constraints (already researched):

- Forge is Java 17. Android targets API 35 with `arm64-v8a`, `armeabi-v7a`, `x86` and `x86_64` native libraries. There is also a `forge-gui-ios` module (RoboVM). `forge-ai` has no ML dependency today.
- **Plain data plus a Java forward pass:** works for small MLPs. No new dependencies or native libraries, works on iOS. Cannot run sequence models or transformers without a lot of hand-written code.
- **ONNX Runtime:** Java API (`OrtEnvironment.createSession(byte[], SessionOptions)`), artifacts `com.microsoft.onnxruntime:onnxruntime` (desktop) and `onnxruntime-android`. Adds native libraries per ABI, grows the APK, needs ProGuard keep rules for `ai.onnxruntime.**` (`forge-gui-android/proguard.cfg` has none). iOS is unresolved.
- **GPU:** ONNX Runtime uses the CPU by default. CUDA cannot ship to ordinary players. Android NNAPI varies and is deprecated. Treat any GPU provider as opt-in with a CPU fallback.
- TensorFlow Lite, PyTorch Mobile, ExecuTorch and DJL were set aside for weak desktop Java or Android support.

Candidate designs from the original ticket:

- **A: opcode-based sequence model.** State serialised into tokens, decisions emitted as tokens. The first review preferred scoring the engine's legal choices over emitting tokens. `llm_spec/dsl_prototype/` is an empty directory in the main checkout.
- **B: several encoders feeding a decision model** (card, pool, board, hand, stack), joined by shared embeddings, per-situation heads or a pooled vector.
- **C: hand-picked features into a simple model** (linear, small MLP, gradient-boosted trees), the same shape as the Winston weights.

Feature parity: Java should be the only feature extractor, logs carry the extracted tensors, and a golden test checks exported weights give the same output in Java and PyTorch on fixed inputs within a tolerance (about 1e-5).

The full first-session brief (duel findings, hybrid-search idea, difficulty slider, 4-player fallback) is `concepts_brief_duel_models.md` in the brainstorm workspace and may not be in the repo. The key points are the sections above.
