# Ticket 03: Winston AI turn pacing and visibility

Run `/egm:egm-brainstorm` with the following concept. The Winston pile UI (the old ticket 02) is designed in `docs/designs/winston-draft.md`; read it first.

## Concept

In Winston draft I want to see what the AI is doing at every step. Today the AI turn passes without a visible record. I want:

- A visible pause while the AI looks at each pile.
- A visible indication of which pile the AI is evaluating and its decision (take or pass) at each step.
- A readable history of the turn so I can see what happened afterward.
- Pause length that can be configured.

## Starting points in the code

- `forge-gui/src/main/java/forge/gamemodes/limited/WinstonDraftAI.java`
- `WinstonDraft.java`
- The `WinstonDraftController` and the event stream from `docs/designs/winston-draft.md`.
- `huig_finetune_winston.py` and `llm_spec/` in the repo root appear to hold earlier Winston AI work. Read them before deciding anything about AI behavior.

## Questions to drill into

- Is the AI decision computed instantly and only displayed with delays, or does the delay belong in the engine?
- How is the delay configured (fixed seconds, min/max range, or a speed setting)?
- Should the user be able to skip or speed up the replay?
- Should the AI's reasoning (card scores) be shown, or only its action?
- What happens on network drafts, where other humans are waiting?

## Likely objections to prepare for

- Putting sleeps in the engine thread makes testing slow and freezes the UI. The pacing should live in the presentation layer.
- A step-by-step replay and a live animation are two different designs.

## Status

The Winston brainstorm (2026-12-15, `concepts_brief.md`) settled the interface: the engine returns events (counts and pile numbers, no card identities for opponents) and each screen replays them at its own pace, so pacing is a view change. Decisions on AI seats are in ticket 15.

Implemented (2026-12-15, `docs/designs/winston-draft.md`): `WinstonRunner` takes a `pauseMillis` before each AI turn and `WinstonSession.DEFAULT_PAUSE_MILLIS` is 700. What is left for this ticket: make the pause a setting, and add skip and speed controls to both screens.
