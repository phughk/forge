# Ticket 21: Determinism for training runs

Run `/egm:egm-brainstorm` with this concept when ticket 15's headless runner exists. It is nice to have, not a blocker for ticket 15. This ticket tracks it and is updated as ticket 15 is designed.

## Concept

Paired comparisons (the same packs, shuffles and opening hands for a model seat and a current-AI seat) need seeds that mean the same thing across runs. Today they do not.

## What ticket 15 keeps (cheap, and avoids a later schema change)

- Fix the unseeded draft shuffles: `BoosterDraft` (about lines 824, 933), `LimitedPlayer` (about line 740), `LimitedPlayerAI` (about lines 79, 87, 243: `chooseColor`, `removeWithAny`, `chooseEdition`).
- Record the seed and stream IDs in the log header.
- Derive named streams from (game seed, purpose, seat, index).

## What this ticket covers

- Duel determinism. `MyRandom` is an inheritable thread-local with a counting wrapper. One stream feeds shuffles, AI sampling and cosmetics, so the first divergent AI draw shifts every later draw. `FlatMonteCarloPicker` takes its base seed from the game stream. Constructing AI players draws avatar and sleeve indices from it.
- Duels give equal starting conditions only (packs, shuffles, opening hands), not equal play, unless this ticket changes that. State that honestly in results.
- A test that two same-seed runs give byte-identical logs, with timeouts and flat Monte Carlo off.
- A test that two runs differing in one seat's plug-in show identical shuffles.
- Shared statics for several workers in one JVM: `FModel`, `FlatMonteCarloStats`, `AITimeoutTracker`. One JVM per worker avoids them. Check N games in one JVM against N separate JVMs.
- Memoised gauntlet (evaluation pod) results, keyed by (deck hash, opponent hash, duel artifact hash, seeds). This depends on the above.

## Gates

This ticket gates the golden-log tests and any memoised results. It does not gate drafting or deck building in tickets 17 and 18, which can run without paired seeds.
