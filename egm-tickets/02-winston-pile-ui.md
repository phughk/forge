# Ticket 02: Winston draft pile display

Run `/egm:egm-brainstorm` with the following concept.

## Concept

The current Winston draft screen makes it hard to see what is happening with the piles. I want to:

- See the size of each of the three piles visually (a taller or bigger pile means more cards).
- Know how many cards are in each pile at any time.
- Know which pile I am currently evaluating.
- See the cards in the pile I am deciding whether to take.
- Optionally, animate cards moving between the piles, the deck, and my picks.

## Starting points in the code

- `forge-gui/src/main/java/forge/gamemodes/limited/WinstonDraft.java` (rules and state)
- `forge-gui-desktop/.../deckeditor/controllers/CEditorWinstonProcess.java` (desktop UI)
- `forge-gui-desktop/.../home/sanctioned/CSubmenuWinston.java`, `VSubmenuWinston.java`
- Mobile: check whether Winston has any mobile screen; the grep for Winston in `forge-gui-mobile` only hit `FDeckEditor`.

## Questions to drill into

- What does the current screen show and not show? Take a screenshot or describe it.
- What does "visually estimate the piles" mean: stacked card backs with height, a number, a bar, or all three?
- Should the cards in the other two piles be visible? In real Winston you see only the top card of each pile until you look.
- Is the data model (`WinstonDraft`) already exposing pile contents and sizes to the UI, or does the engine need changes?
- Animation: is this required, or a later layer? Swing animation is expensive to build and maintain.
- Desktop only, or mobile too?

## Likely objections to prepare for

- Animation may cost more than everything else in this ticket and add little. Consider a first version without it.
- The UI and AI pacing (ticket 03) are tightly linked. Decide the interface between them here.
