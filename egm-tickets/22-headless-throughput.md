# Ticket 22: Headless throughput

Deferred. Do this after ticket 15 has a working headless runner. Speed is not a goal of ticket 15.

## Scope

- Measure games, drafts and deck evaluations per hour per core, one JVM against N JVMs.
- A headless profile with a fixed work budget (fixed rollout counts) instead of wall-clock AI budgets, with wall-clock only as a kill that invalidates the game. Wall-clock budgets make results depend on machine load.
- Whatever optimisation the measured numbers justify.

## Why it matters later

A gauntlet (evaluation pod) reward costs dozens of games per deck. One unmeasured guess is about 1.5 decks per hour per core. If that holds, ticket 18 needs the deck-win predictor to replace most game simulation. This ticket supplies the number.

## What ticket 15 does instead

One cheap smoke measurement when the runner first works: run a few games, report games per hour, change nothing. It must not run long and is not an acceptance gate.
