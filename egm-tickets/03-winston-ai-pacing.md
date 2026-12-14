# Ticket 03: Winston AI turn pacing and visibility

Run `/egm:egm-brainstorm` with the following concept. Finish ticket 02 first.

## Concept

In Winston draft I want to see what the AI is doing at every step. Today the AI turn passes without a visible record. I want:

- A visible pause while the AI looks at each pile.
- A visible indication of which pile the AI is evaluating and its decision (take or pass) at each step.
- A readable history of the turn so I can see what happened afterward.
- Pause length that can be configured.

## Starting points in the code

- `forge-gui/src/main/java/forge/gamemodes/limited/WinstonDraftAI.java`
- `WinstonDraft.java`
- The UI controller from ticket 02.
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
