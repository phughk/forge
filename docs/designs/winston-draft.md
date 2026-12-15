# Winston draft as a full mode on both screens

*   **Author:** Hugh Kaznowski
*   **Status:** Draft
*   **Date:** 2026-12-15
*   **Implementation notes:** the code differs from the plan in three places. `SeatPool` was dropped, so `PileChooser.take` takes the pool as a `List<PaperCard>`. The engine and controller tests are in `forge-gui-desktop` (`*Test`, real cards from the shipped cube), not `forge-gui`, because a pile of fake cards cannot be built without the card database. `WinstonSession` (new) creates the game, the AI seats, the worker thread and the controller for both screens. On desktop the pile panel sits above the card list through a new `VCardCatalog.setExtra`, not as a separate docked view.

--------------------------------------------------------------------------------

## Overview

Winston is a draft for two or more players who share one shuffled deck and three piles instead of passing packs around. On your turn you look at the first pile, face up and in full, and either take it or pass. If you pass, one card from the deck is added to that pile and you look at the next pile. If you pass all three piles, you take the top card of the deck without looking at it, and the next player plays. When you take a pile, one card from the deck replaces it.

Forge has a Winston mode today, but it is hard to use and one path ends in a crash. The desktop menu entry is switched off, and adventure classic mode, which is the author's main screen, has no Winston screen at all. This design makes Winston a complete mode on both screens: set it up like a normal draft, draft against the AI, build a deck, and play a match.

## The Problem

1.  **Winston cannot be reached or finished.**
    *   The desktop sidebar line that adds the Winston screen is commented out (`forge-gui-desktop/src/main/java/forge/screens/home/VHomeUI.java`, line 133).
    *   Adventure classic mode (`forge-gui-mobile`) has no Winston screen. Only `FDeckEditor` mentions Winston.
    *   Two defects were verified on 2026-12-15 by running a 2-player draft headless. Saving the AI decks after a draft where the human always takes throws `IndexOutOfBoundsException: toIndex = 3` (`WinstonDraftAI.determineDeckColor`, which takes a sub-list of a list that is never filled). A human who always passes never finishes: the deck reached 0 cards and the draft was still running after 5000 steps (`WinstonDraft.isLastPileAndEmptyDeck` is inverted, and `passActivePile` never forces a take).
2.  **The screen hides what you need to decide.** You cannot see how many cards are in each pile, which pile you are looking at, or what the opponent did. The opponent's whole turn runs inside your click and is only printed to the console.
3.  **The setup is a separate, older flow.** `CSubmenuWinston` uses the old pool-type chooser and a fixed "two players draft 6 packs" text. The normal draft now has a setup panel (`docs/designs/draft-setup-flow.md`) with set and cube rows and a number of players.
4.  **The engine is built on the wrong base.** `WinstonDraft` extends `BoosterDraft`, so it builds 8 unused players, fixes 2 players and 3 piles as shared static values, shuffles with an unseeded random source, and cannot hand opponent events to a screen.

## Goals

*   **G1. A Winston draft runs from start to finish on both screens.** Setup, draft, deck building and a match, on adventure classic mode and on desktop. Done when a 2-player and an 8-player draft each finish in a headless test with every card accounted for, and when a person has played one through on each screen.
*   **G2. The same setup panel as the normal draft.** Sets, cubes, mixed rows and the number of players, without the "pick N" column, because you take whole piles. Winston's default is 2 players (you and one AI), and Winston overrides the set's recommended pod.
*   **G3. Players: 2 to 8.** Real Winston is 2 to 4. Seats 5 to 8 are a house variant that the setup allows.
*   **G4. The shared deck is every player's packs shuffled together.** For 2 players with 3 packs each, 6 packs are shuffled and the first 3 cards start the three piles. Basic lands are removed from the shared deck.
*   **G5. Show the state of the draft.**
    *   The pile you are evaluating is face up in full and clearly marked.
    *   Piles you have looked at and passed are face down with a visible card count that grows by one each time a pile is passed.
    *   The remaining deck count is visible.
    *   The layout adapts to the screen size, because mobile screens are small.
*   **G6. Opponent actions are visible and their cards are not.** The screen shows which pile each opponent took or passed. The engine reports counts and pile numbers and never an opponent's card identity, so the same events can later go over the network.
*   **G7. A standalone engine with a fixed turn order.** Clockwise, with a random first seat. A pass adds one card to the pile. Passing all three piles takes the top deck card. With an empty deck, passing the last non-empty pile forces a take, for every seat including the human.
*   **G8. Fix the verified defects, with tests.** No crash when saving AI decks, and no draft that can loop forever.
*   **G9. AI seats value piles by card quality and colours.** Each seat keeps a running estimate of what a good pick is in this pool, so a cube of strong cards makes passing off-colour cards more reasonable. The first version is small and sits behind a per-seat chooser interface so the trained models of ticket 15 can replace it.
*   **G10. Unlimited basic lands when building decks, in every land style.** The adventure mode editor already offers unlimited basic lands. Winston keeps that and, unlike adventure mode, offers every style.
*   **G11. A gauntlet match after the draft** against the AI decks.
*   **G12. Desktop is re-enabled properly.** The menu entry, the shared setup panel and a real pile view, not only a text caption.

## Non-Goals

*   **Animation** of cards moving between piles, deck and picks. It is a later layer, and the engine's events make it possible without engine changes.
*   **AI pacing and speed settings** (ticket 03). The engine returns events, and each screen decides how fast to replay them.
*   **A stronger AI** (ticket 15). The first version only needs to be flexible, not strong.
*   **Network Winston.** The event design leaves room for it, but the host and protocol are not part of this design.
*   **Free-for-all and Two-Headed Giant matches** (ticket 16).
*   **A generic framework for all draft modes** (ticket 04).
*   **Rules variants** such as scaling the pile count with the number of players, or parallel heads-up tables.
*   **Quest and Adventure event drafts.** They keep their own flows (ticket 14).

## Open Questions

*   **Basic lands on desktop.** Decided: truly unlimited, every style, through a dialog that takes a count and a style (no fixed 30 per basic). Still to read before coding: what the existing `addBasicLands` dialog already supports, and how the adventure editor's infinite land source is built, so both editors behave alike.
*   **Pile view on desktop.** Which existing Swing classes should the new pile view reuse, and how much of `CEditorWinstonProcess` can be kept?
*   **Pool size across seats.** Seats take different numbers of cards. Is that accepted as part of Winston, or does the design need a balancing rule?
*   **The empty-deck rule.** The design assumes a forced take for every seat when the deck is empty and the last non-empty pile is passed. Confirm this is the rule you want.
*   **Saved Winston drafts.** Old saved groups hold one AI deck and new ones hold one per other seat. How should the load screens and the gauntlet treat both?

## Critical User Journeys (CUJs)

### CUJ 1: Play a 2-player Winston draft on adventure classic mode

*   **Given**: The player opens Booster Draft's Winston entry in the adventure classic New Game menu. The setup shows 3 rows of the newest set and 2 players.
*   **When**: The player taps Start. The first pile is shown face up, with the other two piles face down and a count on each. The player passes pile 1, which grows by one card, then takes pile 2. The opponent takes pile 1. This continues until the piles and deck are empty.
*   **Then**: The screen names each opponent action ("opponent took pile 1") and never shows the cards. The draft ends, the deck editor opens with the drafted pool and unlimited basic lands, and the player can start a gauntlet match.

### CUJ 2: Play a larger Winston draft on desktop

*   **Given**: The player opens the desktop Winston menu entry, picks 4 players and sets 3 cube rows in the shared setup panel.
*   **When**: The player starts the draft. The seats play in clockwise order from a random first seat, and the AI seats take or pass piles using card quality and colours.
*   **Then**: The pile view shows the evaluated pile, the face-down pile counts, the deck count and a short line for each AI turn. The draft finishes, every AI seat has a deck, and a gauntlet runs against them.

### CUJ 3: Pass everything at the end of the deck

*   **Given**: The deck is empty, and one non-empty pile is left.
*   **When**: The active player passes that pile.
*   **Then**: The player is made to take it. The draft ends when all piles are empty, and the test that always passes terminates.

## Technical Plan (Architecture)

### Background and terms

*   **Seat:** one player in the draft. The human is always seat 0. The first seat to play is random, and play then moves clockwise (seat 0, 1, 2, ...).
*   **Pile:** one of the three face-up or face-down stacks of cards. **Deck:** the shared face-down stack the piles refill from.
*   **Turn:** one seat's go. The seat looks at pile 1, 2, 3 in order and takes or passes each. Passing adds one card from the deck to that pile. Taking gives the seat the whole pile and puts one card from the deck on the empty pile. Passing all three piles gives the seat the top deck card, blind.
*   **Event:** a record of something that happened. Events about the human's own cards carry cards. Events about other seats carry only seat, pile number and counts.

### Layers

```mermaid
flowchart TB
    subgraph gui["forge-gui (no Swing or libGDX imports)"]
        direction TB
        subgraph setup["setup"]
            PackRows["PackRows<br/>(rows, cascade, fills, stock)"]
            DraftSetup["DraftSetup<br/>(+ pod, picks)"]
            WinstonSetup["WinstonSetup<br/>(+ pod, default 2)"]
            Planner["PackPlanner -> PlannedDraft"]
            PackRows --> DraftSetup
            PackRows --> WinstonSetup
            WinstonSetup --> Planner
        end
        subgraph winston["winston engine"]
            Game["WinstonGame<br/>(rules, no threads)"]
            Runner["WinstonRunner<br/>(worker thread)"]
            Chooser["PileChooser + PickTracker<br/>(one per AI seat)"]
            Builder["WinstonDeckBuilder"]
            Game --> Runner
            Chooser --> Runner
        end
        subgraph control["controllers"]
            SetupCtl["WinstonSetupController"]
            DraftCtl["WinstonDraftController<br/>(events -> view calls)"]
        end
        Planner -->|"PlannedDraft + seed"| Game
        Runner -->|"events (listener)"| DraftCtl
        DraftCtl --> Builder
    end
    subgraph desktop["forge-gui-desktop"]
        DV["VSubmenuWinston + setup panel"]
        DP["VWinstonPiles + CEditorWinstonProcess"]
    end
    subgraph mobile["forge-gui-mobile (adventure classic)"]
        MV["NewWinstonScreen + DraftSetupPane"]
        MP["WinstonDraftScreen -> FDeckEditor"]
    end
    SetupCtl --- DV
    SetupCtl --- MV
    DraftCtl --- DP
    DraftCtl --- MP
```

The turn rules, as a flow:

```mermaid
flowchart TD
    A([Seat's turn begins]) --> B[Look at the first non-empty pile]
    B --> C{Take or pass?}
    C -->|take| D[Seat gets the pile<br/>one deck card refills it]
    C -->|pass| E{Deck empty and<br/>last non-empty pile?}
    E -->|yes| D
    E -->|no| F[One deck card is added to the pile]
    F --> G{Another non-empty pile?}
    G -->|yes| H[Look at the next pile] --> C
    G -->|no| I{Deck has cards?}
    I -->|yes| J[Seat takes the top deck card, blind]
    I -->|no| K
    D --> K[Turn ends: next seat clockwise]
    J --> K
    K --> L{All piles and deck empty?}
    L -->|yes| M([Finished])
    L -->|no| A
```

### 1. The engine: `WinstonGame` and `WinstonRunner`

The engine is a new standalone package in `forge-gui`: `forge.gamemodes.limited.winston`. It does not extend `BoosterDraft`, has no player objects for unused seats, and has no shared static state. The old `WinstonDraft` and `WinstonDraftAI` are removed.

**`WinstonGame`** holds the rules and state, and runs on one thread with no waiting.
*   Built from a `PlannedDraft` and a seed: flatten every pack of the plan's round, remove basic lands (one named place, with the dropped count logged), shuffle with `new Random(seed)`, then deal the first three cards onto the three piles. The number of seats is the plan's pod size.
*   Queries: `seats()`, `currentSeat()`, `activePile()`, `pileSize(i)`, `deckSize()`, `poolOf(seat)` and `isFinished()`. The face-up cards of the evaluated pile come from a separate `evaluatedPile()` that the controller exposes only to the human.
*   Commands: `take()` and `pass()`, each returning the list of events they produced. They enforce the rules:
    *   A pass adds one deck card to the pile, if the deck has any.
    *   After the third pass the seat takes the top deck card, if the deck has any.
    *   **Empty deck:** when the deck is empty and the seat passes the last non-empty pile, it is made to take that pile instead. This applies to every seat. This fixes the verified endless loop.
    *   The game ends when all three piles and the deck are empty.
*   Every state change is expressed as an event. `WinstonGame` never returns a card for another seat.

**`WinstonRunner`** is a thin wrapper that adds the listener and the worker thread (decision: listener callbacks on a worker thread).
*   It owns one single-thread executor. When it is an AI seat's turn, the runner asks that seat's `PileChooser` to take or pass, calls `WinstonGame`, and sends each event to the `WinstonListener` on the worker thread.
*   When it is the human's turn, it sends the `PileShown` event and then waits. The screen calls `take()` or `pass()` on the runner, which hands the decision to the worker and continues.
*   `stop()` ends the worker at the next turn boundary, for when the player backs out.
*   A constructor takes an `Executor`, so a test can pass a same-thread executor and get events in order without waiting.
*   Pacing (ticket 03) is a delay in the listener or in the runner between AI turns. The rules do not change.

**Events** (a sealed interface in `forge-gui`). All carry the seat number.
*   `Started(seats, firstSeat)`
*   `TurnStarted(seat)`
*   `PileShown(seat, pile, size)` and, for the human only, `HumanSees(pile, cards)`
*   `Passed(seat, pile, newSize)`
*   `Took(seat, pile, count)` and, for the human only, `HumanGained(cards)`
*   `BlindDrew(seat)`, with `HumanGained(cards)` for the human
*   `PileRefilled(pile, newSize)`
*   `Finished`

An AI seat's `Took` event carries a count and never cards. The type system keeps the only card-carrying events to the human (`HumanSees` and `HumanGained`), so a log, animation or network layer built on the events cannot leak an AI pick.

### 2. AI seats: `PileChooser` and `PickTracker`

*   `PileChooser.decide(PileView pile, SeatPool pool, PickTracker tracker, int deckSize)` returns take or pass. `PileView` carries only what a real player at the table could see: the evaluated pile's cards, and the sizes of the other piles. It never contains the deck or the other piles' contents. It uses no UI types, so the trained models of ticket 15 can implement it.
*   **First implementation, `HeuristicPileChooser`:**
    *   A pile's value is the sum of the in-colour scores of its cards, from `CardRanker.getScores` (it returns a numeric score per card) and the seat's colours from `DeckColors`, the same pieces the booster draft AI uses.
    *   `PickTracker` keeps a running estimate of what a good pick is in this pool: for example the average score of cards the seat has taken, and the highest score seen. In a cube of strong cards the bar rises, so off-colour cards are passed more often.
    *   The chooser compares the pile's value with the expected value of a blind draw and adds a small per-seat random "greed" so seats differ.
*   Each seat has its own `PileChooser` and `PickTracker`. The default is the heuristic one. The interface is the only place where ticket 15 plugs in.

### 3. Setup: shared parts, not a shared model (decision)

Winston reuses the sensible parts of the booster draft setup and does not share one model with it.
*   **Extracted and shared in `forge-gui`: `PackRows`.** It holds the rows, the source and booster cascade, add and remove with the 12-row cap, the fills (Chaos, re-roll, block, cube import) and the cube stock modes. These are the parts that are the same for both. `DraftSetup` is rewritten to hold a `PackRows` plus the pod size and the pick rules. Its public methods stay the same so the desktop panel, the mobile pane and their tests keep working.
*   **New `WinstonSetup`:** a `PackRows` plus the pod size (default 2, range 2 to 8). It has no pick rules and no recommended pod. It can produce a `ResolvedSetup` for the planner with every row's pick fixed at one.
*   **Planner:** `PackPlanner.plan` gains an argument that turns off the pack-lap warning, because packs are not passed around in Winston. The slot checks and the stock accounting stay.
*   **Controllers:** a `WinstonSetupController` is a separate class. The row events (`onSourceChosen`, `onBoosterChosen`, `onAddRow`, `onRemoveRow`, `onFill`, `onImportCube`, `onShowAll`) move into a small `PackRowEvents` interface that both controllers implement, so the two panel views call the same methods. `onPickChosen` stays only on `DraftSetupController`.
*   **Views:** the desktop `VDraftSetupPanel` and the mobile `NewDraftScreen.SetupPane` take a `showPicks` flag (a view concern) that leaves the picks combo out. Winston's setup screens use the same widgets, so the layouts stay in step. If a shared row widget turns out to be a poor fit, copy it, since sharing is not a goal on its own.

### 4. After the draft: pools, decks and the match

*   `WinstonDeckBuilder` turns each seat's pool into a deck. It reuses `BoosterDeckBuilder` and `DeckColors` with the colours the `PickTracker` settled on. A seat with a pool that is too thin for a deck is a known risk (see Risks).
*   Saving writes a `DeckGroup` to `FModel.getDecks().getWinston()` with the human's deck and one AI deck for each other seat. Old saved groups hold a single AI deck and still load.
*   The match is a gauntlet: `LimitedMatch.launchGauntlet(GameType.Winston, humanDeck, aiDecks.size())` already plays the AI decks in order, one opponent per round. Ticket 16 adds free-for-all and Two-Headed Giant.
*   **Basic lands.** Both deck editors offer unlimited basic lands in every style, unlike adventure mode, which limits the style. The desktop route is set in Step 6. The adventure classic route is read first, then recorded in the pull request.

### 5. Desktop

*   Uncomment the `VSubmenuWinston` line in `VHomeUI.java` (line 133).
*   `VSubmenuWinston` and `CSubmenuWinston` replace the "New Winston Draft Game" button and the `LimitedPoolType` chooser with the shared setup panel (`showPicks` off). `setupDraft` builds a `PlannedDraft` through `WinstonSetupController` and starts the draft. The stale "two players draft 6 packs" text is replaced.
*   A new pile view shows the three piles: the evaluated pile in full with its cards, the other piles as face-down stacks with a count and a text label, the deck count and one line per AI turn. `CEditorWinstonProcess` becomes a thin `WinstonDraftView`, driven by `WinstonDraftController`, and no longer repurposes the Add buttons as Take and Pass.

### 6. Adventure classic (libGDX)

*   `NewGameMenu` gets a Winston entry (`NewWinstonScreen`), built on the shared setup pane with the picks combo hidden.
*   `WinstonDraftScreen` is a dedicated pile screen. It shows the evaluated pile as a scrollable card grid, the other piles as a rail of face-down stacks with counts (a row on wide screens, a top strip on narrow ones), the deck count and a log line for each AI turn. The evaluated pile is marked by position, a text label ("Evaluating pile 2") and the Take and Pass buttons attached to it, not by colour alone. The screen receives events on the worker thread and marshals them to the UI thread with `FThreads.invokeInEdtLater`.
*   When the draft ends, the screen opens `FDeckEditor` with `EditorConfigWinston` and the human's pool. `DraftingProcessScreen` is not reused, because it assumes a `BoosterDraft`.
*   A load screen for saved Winston decks, modelled on `LoadDraftScreen`, with an entry in `LoadGameMenu`. A `Winston` case is added to both `ViewWinLose` files so the end-of-match screen handles it.

### 7. Verified defects and how the design removes them

| Defect (verified 2026-12-15) | Cause | Removed by |
| --- | --- | --- |
| `IndexOutOfBoundsException: toIndex = 3` when saving AI decks | `colorPreference.subList(0, 3)` on a list that is never filled (`WinstonDraftAI.java:36`) | `WinstonDeckBuilder` takes colours from the `PickTracker`, which is filled as the seat picks |
| Always passing never ends | `isLastPileAndEmptyDeck` is inverted and `passActivePile` never forces a take | The empty-deck rule inside `WinstonGame.pass()`, tested by a policy that always passes |

### 8. Risks

*   **Thin AI pools.** With 8 players the shared deck is split eight ways and some seats may end with too few playable cards for `BoosterDeckBuilder`. This is not verified. The first engine test run should build decks for 8 seats and report pool sizes.
*   **Threads.** The listener runs on a worker thread, so both screens must hand events to their own UI thread. A view that forgets will fail intermittently. The `WinstonRunner` takes an `Executor` so tests can run it without a thread.
*   **Seat balance.** Seats take different numbers of cards. This is part of Winston, but a fixed turn order with a random first seat may advantage some seats. A simulation of AI-only drafts at 2, 4 and 8 seats should measure pool sizes before this is accepted.
*   **Saved decks.** Old saved groups have one AI deck. The load screens and the gauntlet must cope with groups of different sizes.
*   **Refactor of `DraftSetup`.** Extracting `PackRows` touches the code shipped in the setup flow. Its existing tests (`DraftSetupShould`, `ResolveShould`, `DraftSetupControllerShould`) must pass unchanged.

## Alternatives Considered

Where the author chose one option from several, the author gave the choice and no separate reason. The reasons below are the technical trade-offs that were weighed at the time.

1.  **Keep `WinstonDraft` as a subclass of `BoosterDraft` and fix it.**
    *   Rejected by author: the subclass builds 8 unused `LimitedPlayer`s, returns 7 empty AI decks from `getDecksAsGroup()`, reuses `nextBoosterGroup` as the pile index, shares mutable static values for the number of players and piles, and forces the screens to downcast. Mobile code also expects a `BoosterDraft`, which blocks a clean Winston path.
2.  **Engine flow: one call that runs the AI seats and returns the whole event list (option A), or one `step()` call per seat (option B).**
    *   Not chosen by the author; the author chose listener callbacks on a worker thread.
    *   A would make a tap wait while every AI seat plays, so a slow AI (ticket 15) needs a background thread in each screen. B needs each screen to write and keep a correct `step()` loop. Both are simpler to test than a listener. The design keeps that testability by splitting the rules (`WinstonGame`, no threads) from the runner that owns the thread.
3.  **Setup: a draft mode inside the shared `DraftSetup` (option A), a Winston wrapper with a subclassed controller (option B), or small flags on the views and planner (option C).**
    *   Rejected by author: the author asked not to tie the two setups together, and to reuse only what is sensible. The design shares `PackRows` and the row events and keeps the pod and pick rules separate.
    *   A would fill the shared model with mode checks as more draft modes arrive (ticket 04). B would need every edit method forwarded and tested twice. C would leave pick values in a Winston setup that nothing validates.
4.  **Parallel heads-up tables for more than two players.**
    *   Rejected for the first version: it breaks the one shared deck, which is part of what Winston is.
5.  **Rules variants: more piles for bigger pods, a rotating start pile, a pile that must be taken at a size cap.**
    *   Not adopted: the author chose fixed three piles and clockwise play from a random first seat. These stay as ideas for a later ticket.
6.  **A cheap AI that rolls a die from pile size (the current rule), run once per seat.**
    *   Rejected by author: the author wants piles valued by card quality and colours with a running tracker. The die rule ignores the cards, so a pile of great cards and a pile of blanks of the same size are valued the same.
7.  **A text caption on desktop (re-enable the menu and show counts in the title).**
    *   Rejected by author: desktop should be done properly, with a real pile view.
8.  **Reuse `DraftingProcessScreen` for the adventure classic Winston screen.**
    *   Rejected: it takes a `BoosterDraft` and reads `getHumanPlayer().nextChoice()`, neither of which Winston has. A dedicated pile screen that hands off to `FDeckEditor` is smaller than adapting it.
9.  **A carousel for the piles on mobile.**
    *   Not adopted: swiping suggests looking at piles out of order, which Winston does not allow. The design uses an evaluated-pile view with a rail of face-down piles.
10. **Save Winston drafts in the normal draft list.**
    *   Rejected: it mixes the two lists and skips the existing `GameType.Winston` storage, `DeckProxy.getWinstonDecks` and `EditorConfigWinston`, all of which already work.
11. **Match against one chosen or fixed AI deck.**
    *   Rejected by author: a gauntlet through the AI decks. Free-for-all and Two-Headed Giant are wanted later and live in ticket 16.

## Detailed Implementation

Paths are from the repository root. "New" files do not exist yet. The build order below is also the commit order: one pull request made of stacked commits, one per step, and each step compiles and passes the existing tests before the next starts. Tests in `forge-gui` are named `*Should` (the surefire pattern in `forge-gui/pom.xml`). Tests in `forge-gui-desktop` are named `*Test` and use `TestUtils.ensureFModelInitialized()` when they need card data. The build needs the online command `mvn -pl <module> -am test -Dtest=... -Dsurefire.failIfNoSpecifiedTests=false`, and checkstyle fails on unused imports. `.toList()` is banned in main sources of core, game, ai and gui.

### Step 0: Tests that record the defects (forge-gui-desktop)

*   **New** `forge-gui-desktop/src/test/java/forge/gamemodes/limited/WinstonLegacyDefectsTest.java`: runs the old `WinstonDraft` headless (`WinstonDraft.createDraft(LimitedPoolType.Full)`) with two policies: always take, then call `getComputerDecks()`, and always pass. It asserts today's behaviour, namely that saving throws `IndexOutOfBoundsException` and that always-pass does not finish in 5000 steps. Why: it proves the defects on the commit before the rewrite, so the later commit that removes `WinstonDraft` also deletes this test and the reader can see the cause. This step is committed first.

### Step 1: Extract `PackRows` from `DraftSetup` (forge-gui, no behaviour change)

*   **New** `forge-gui/src/main/java/forge/gamemodes/limited/setup/PackRows.java`: the rows, the source and booster cascade (`resolve` of rows only), `addRow` (cap 12), `removeRow` (row 1 refused), `setSource` (including a cube on row 1 applying the cube's `NumPacks`), `setBooster`, `followAbove` for source and booster, `setStock`, `fillChaos`, `rerollAll`, `fillBlock`, `fillImport`, `setShowAll`, and the notes list. These move out of `DraftSetup.java`. The class takes the `SetCatalog`. Why: Winston and the booster draft share exactly these parts, and nothing else.
*   **Modify** `forge-gui/src/main/java/forge/gamemodes/limited/setup/DraftSetup.java`: it now holds a `PackRows`, the pod (`Integer`, null means default) and the per-row pick rules. It keeps every public method it has today (they delegate), so `DraftSetupController`, the desktop and mobile views and the tests keep working. `resolve()` combines `PackRows`' resolved rows with pod and picks. Why: the extraction must not change what the booster draft does.
*   **New** `forge-gui/src/main/java/forge/gamemodes/limited/setup/PackRowEvents.java`: an interface of the row events a setup view can fire: `onSourceChosen(int, PackSource)`, `onBoosterChosen(int, BoosterChoice)`, `onAddRow()`, `onRemoveRow(int)`, `onFill(String)`, `onFillBlock(String)`, `onImportCube(String)`, `onShowAll(boolean)`, `onPodChosen(int)`, `onStart()`. Why: the two panels' row widgets call these through one interface, so each controller implements it and the views stay shared.
*   **Modify** `forge-gui/src/main/java/forge/gamemodes/limited/setup/DraftSetupController.java`: `implements PackRowEvents`. It keeps `onPickChosen`. No other change.
*   **Verify** `forge-gui/src/test/java/forge/gamemodes/limited/setup/DraftSetupShould.java`, `ResolveShould.java` and `DraftSetupControllerShould.java` pass unchanged. Why: this is the guard that the extraction changed nothing.
*   **New** `forge-gui/src/test/java/forge/gamemodes/limited/setup/PackRowsShould.java`: the cascade, the row cap, the cube row-count rule and the fills, tested on `PackRows` alone with `FakeSetCatalog`.

### Step 2: `WinstonSetup`, its controller and the planner flag (forge-gui)

*   **New** `forge-gui/src/main/java/forge/gamemodes/limited/setup/WinstonSetup.java`: a `PackRows` plus the pod (default 2, range 2 to 8). `createDefault(catalog, today)` gives the same three rows as the booster draft. `resolve()` returns a `ResolvedSetup` with every row's pick fixed at `PickRule.of(1)` and the pod it holds. Why: Winston has a pod and rows and nothing else.
*   **Modify** `forge-gui/src/main/java/forge/gamemodes/limited/setup/PackPlanner.java`: `plan(ResolvedSetup, long seed, boolean warnAboutLaps)`. The existing two-argument `plan` calls it with true. Winston passes false, so the lap warning (`later * pod + (first - later)` against the pack size) is skipped. Why: packs are not passed in Winston.
*   **New** `forge-gui/src/main/java/forge/gamemodes/limited/setup/WinstonSetupController.java`: implements `PackRowEvents`. The same constructor seams as `DraftSetupController` (view, catalog, planner, worker, UI executor, date, seeds, starter predicate). It plans with `warnAboutLaps` false. It has no `onPickChosen`. It reuses `DraftSetupView`, and its `setChoices` and `showRows` calls pass rows whose pick is hidden by the view.
*   **Modify** `forge-gui/src/main/java/forge/gamemodes/limited/setup/DraftSetupView.java`: add a default method `default void setPicksVisible(boolean visible) { }`. The Winston controller calls it with false after it builds. Why: a default method does not break the existing implementers (the desktop panel, the mobile pane, and the fake view in tests).
*   **New** `forge-gui/src/test/java/forge/gamemodes/limited/setup/WinstonSetupShould.java` and `WinstonSetupControllerShould.java`: default pod 2, picks resolved to one, no pick events, and start flows (same cases as `DraftSetupControllerShould`, using a fake view).
*   **Modify** `forge-gui-desktop/src/test/java/forge/gamemodes/limited/setup/PackPlannerTest.java`: add a case that a Winston plan with `warnAboutLaps` false has no lap warning where the booster plan has one.

### Step 3: The engine (forge-gui, package `forge.gamemodes.limited.winston`)

All new. No file imports Swing or libGDX.

*   `WinstonEvent.java`: the sealed interface and its records (`Started`, `TurnStarted`, `PileShown`, `HumanSees`, `Passed`, `Took`, `HumanGained`, `BlindDrew`, `PileRefilled`, `Finished`). `HumanSees` and `HumanGained` are the only records with cards. Why: the type itself keeps AI cards out of events.
*   `WinstonListener.java`: `void onEvent(WinstonEvent event)`.
*   `WinstonGame.java`: the rules, single-threaded. Built by `fromPlan(PlannedDraft plan, long seed)` (flatten the round's packs, drop basic lands and log how many, shuffle with `new Random(seed)`, deal the first three cards to the piles, pick the first seat with the same `Random`). Pseudocode for the turn:

    ```
    take():  pile = active; gain(seat, pile.cards); pile.clear(); refill(pile)
             events: Took(seat, pile, n), PileRefilled(pile, size); endTurn()
    pass():  if deck empty and active is the last non-empty pile: return take()
             refill(active); events: Passed(seat, pile, newSize)
             active = next non-empty pile after active
             if none: if deck not empty: gain(seat, deck.pop()); events: BlindDrew(seat)
                      endTurn()
    endTurn(): active = first non-empty pile; seat = next seat clockwise
               if all piles empty and deck empty: Finished
    ```
*   `PileChooser.java`, `PileView.java`, `SeatPool.java`, `PickTracker.java`: the AI interface and its inputs, as in the Technical Plan. `PileView` holds the evaluated pile's cards and the other piles' sizes only.
*   `HeuristicPileChooser.java`: values the pile as the sum of in-colour `CardRanker.getScores` values for the seat's `DeckColors`, compared with the expected value of a blind draw, with per-seat random greed. `PickTracker` keeps the running estimate (the average and best score the seat has taken, and the highest score seen so far).
*   `WinstonRunner.java`: constructor takes the game, one `PileChooser` per AI seat, a `WinstonListener` and an `Executor`. `start()`, `take()`, `pass()` (the human), `stop()`. AI turns run on the executor. Delay between AI turns is a constructor parameter (zero by default), so ticket 03 can set it.
*   `WinstonDeckBuilder.java`: `buildDeck(SeatPool, PickTracker, landSet)` returns a `Deck` using `BoosterDeckBuilder` (`new BoosterDeckBuilder(pool, colors).buildDeck(landSet)`) with the colours from the tracker. It returns a legal deck even for a thin pool by adding lands.
*   **Tests (`forge-gui/src/test/java/forge/gamemodes/limited/winston/`, `*Should`):**
    *   `WinstonGameShould`: the piles start with one card each; a pass adds one card to the passed pile; a take refills; passing all three takes the deck's top card; the empty-deck forced take; every card ends in exactly one pool (conservation) for 2, 4 and 8 seats; the same seed gives the same draft; a random-policy fuzzer and an always-pass policy both finish.
    *   `WinstonRunnerShould`: with a same-thread executor, events arrive in order; no event for an AI seat contains a card (checks `HumanSees` and `HumanGained` are the only card-carrying records); `stop()` ends the draft at a turn boundary.
    *   `HeuristicPileChooserShould`: it takes a pile of in-colour high scorers and passes a pile of off-colour low scorers, and a higher running bar passes more.
*   **New** `forge-gui-desktop/src/test/java/forge/gamemodes/limited/winston/WinstonDraftRealDataTest.java`: with the card database, plan a 3-row draft for 2, 4 and 8 seats, run it to the end with the heuristic AI, build every seat's deck, print the pool sizes, and assert that every deck passes `LimitedMatch.getDeckProblem` for `GameType.Winston`. Why: this is the check for thin pools at 8 seats and for seat balance.

### Step 4: Draft controller, saving and removal of the old engine (forge-gui)

*   **New** `forge-gui/src/main/java/forge/gamemodes/limited/winston/WinstonDraftView.java`: the view interface the controller talks to: `showPiles(List<PileInfo>)` (index, size, face-up or down, cards only for the evaluated pile), `showDeck(int)`, `showEvaluating(int pile)`, `showLogLine(String)`, `setActionsEnabled(boolean)` and `showFinished()`. All default-method-free and Swing-free.
*   **New** `forge-gui/src/main/java/forge/gamemodes/limited/winston/WinstonDraftController.java`: implements `WinstonListener`. It turns events into view calls, keeps the pile sizes and deck count, makes the log lines (using localization keys), enables Take and Pass only on the human's turn and sends view calls through a UI `Executor` it is given (`SwingUtilities::invokeLater` on desktop, `FThreads::invokeInEdtLater` on mobile, a direct executor in tests). It saves on finish: it builds each seat's deck with `WinstonDeckBuilder`, creates a `DeckGroup` with the human deck and one AI deck per other seat, and stores it in `FModel.getDecks().getWinston()`. Why: both screens need the same behaviour, and it is testable with a fake view.
*   The old `WinstonDraft` and `WinstonDraftAI` stay in the tree in this step, because the desktop Winston screen still uses them until Step 6.
*   **New** `forge-gui/src/test/java/forge/gamemodes/limited/winston/WinstonDraftControllerShould.java`: with a fake view and a same-thread executor, a 2-seat game updates counts and marks the evaluated pile, logs each AI turn, disables actions on AI turns, and saves a group with `pod - 1` AI decks.

### Step 5: Localization

*   **Modify** `forge-gui/res/languages/en-US.properties` and `es-ES.properties` (next to `lblWinston`, line 700 in `en-US.properties`): add the keys below. Other languages fall back to English.

    | Key | English |
    | --- | --- |
    | `lblWinstonEvaluating` | Evaluating pile {0} |
    | `lblWinstonPileCount` | Pile {0}: {1} cards |
    | `lblWinstonDeckCount` | Deck: {0} cards |
    | `lblWinstonTake` | Take pile |
    | `lblWinstonPass` | Pass pile |
    | `lblWinstonOppTook` | {0} took pile {1} ({2} cards) |
    | `lblWinstonOppPassed` | {0} passed pile {1} |
    | `lblWinstonOppBlind` | {0} took the top card of the deck |
    | `lblWinstonYouBlind` | You took the top card of the deck |
    | `lblWinstonNewDraft` | New Winston Draft |
    | `lblWinstonYourTurn` | Your turn |

*   **Modify** `docs/How-to-Build-a-Cube.md` only if it mentions the Winston menu (a search found no mention; no change expected).

### Step 6: Desktop

*   **Delete** `forge-gui/src/main/java/forge/gamemodes/limited/WinstonDraft.java` and `WinstonDraftAI.java`, and `forge-gui-desktop/src/test/java/forge/gamemodes/limited/WinstonLegacyDefectsTest.java` (Step 0). **Modify** `forge-gui/src/main/java/forge/gamemodes/limited/BoosterDraftAI.java` only if it still references the deleted classes (a search for `WinstonDraftAI` lists it). Leave `IBoosterDraft.isPileDraft` and `BoosterDraft.isPileDraft` in place: `forge-gui-desktop/src/test/java/forge/BoosterDraftTest.java` implements `IBoosterDraft`, and a removed method would break it. Why: this is the commit where nothing uses the old engine any more, and it removes the defects with it.
*   **Modify** `forge-gui-desktop/src/main/java/forge/screens/home/VHomeUI.java`: uncomment line 133 (`allSubmenus.add(VSubmenuWinston.SINGLETON_INSTANCE);`). Why: the menu entry is the first thing the author could not see.
*   **Modify** `forge-gui-desktop/src/main/java/forge/screens/home/sanctioned/VDraftSetupPanel.java`: a `showPicks` flag (constructor argument, default true). When false, the picks combo is not added to each row. Implement `setPicksVisible`. Why: Winston reuses the panel.
*   **Modify** `forge-gui-desktop/src/main/java/forge/screens/home/sanctioned/VSubmenuWinston.java`: replace `btnBuildDeck` ("New Winston Draft Game") and the "two players draft 6 packs" text with a `VDraftSetupPanel(showPicks=false)`. Add a `getPnlSetup()` getter.
*   **Modify** `forge-gui-desktop/src/main/java/forge/screens/home/sanctioned/CSubmenuWinston.java`: remove `setupDraft` and the `LimitedPoolType` chooser. In `initialize()` create a `WinstonSetupController` with the real seams and a starter that creates the `WinstonGame` and runner and opens `CEditorWinstonProcess`. Change the focus fallback in `update()` from `getBtnBuildDeck()` to the panel's Start button. Keep the deck list and match start, and start the match with `launchGauntlet` against all AI decks instead of `subList(0, 1)`.
*   **New** `forge-gui-desktop/src/main/java/forge/screens/deckeditor/views/VWinstonPiles.java`: the pile view panel. It draws the evaluated pile as a card list in the existing `CardManager` and the other piles as three tiles, each a face-down stack icon (a taller stack for a bigger count), the count as text and a "pile N" label. It also draws the deck count and a scrolling log of AI turns. Why: the author wants a real pile view on desktop, not only a caption.
*   **Rewrite** `forge-gui-desktop/src/main/java/forge/screens/deckeditor/controllers/CEditorWinstonProcess.java`: it implements `WinstonDraftView` and delegates events to `WinstonDraftController`. The Take and Pass buttons are real buttons, no longer the Add and Add4 buttons. The player's picks fill the deck manager. When the draft finishes, the editor shows the human's pool with unlimited basic lands (Step 6, below).
*   **Unlimited basic lands in every style (desktop):** **Modify** `forge-gui-desktop/src/main/java/forge/screens/deckeditor/controllers/CEditorLimited.java` (`addBasicLands`, line 198) so the Winston editor adds any number of any basic land in any available art style, with no fixed count and nothing pre-filled in the sideboard. Why: the draft goal G10 is unlimited lands in every style. The edit reads how `addBasicLands` and the 30-per-basic code in `CEditorWinstonProcess.getPlayersDeck` work today, then replaces the fixed 30 with the dialog's count. If the existing dialog already takes a count and a style, only the Winston editor's call changes. The route taken is recorded in the pull request.
*   **Modify** `forge-gui-desktop/src/main/java/forge/screens/match/ViewWinLose.java` (line 92): add `Winston` to `case Draft, CommanderDraft, Sealed:` if the same buttons apply, after reading what the Draft case does.
*   **New** `forge-gui-desktop/src/test/java/forge/screens/home/sanctioned/` tests are not needed for `VWinstonPiles` (Swing). The click path is covered by `WinstonSetupControllerShould` and `WinstonDraftControllerShould`, and the author plays one draft through.

### Step 7: Adventure classic (forge-gui-mobile)

*   **Modify** `forge-gui-mobile/src/forge/screens/limited/NewDraftScreen.java`: extract the private inner class `SetupPane` into a top-level `forge-gui-mobile/src/forge/screens/limited/DraftSetupPane.java` that takes a `showPicks` flag and a `PackRowEvents` controller. `NewDraftScreen` uses it unchanged for the booster draft. Why: both setup screens share one pane, and the pane stays thin.
*   **New** `forge-gui-mobile/src/forge/screens/limited/NewWinstonScreen.java`: a `LaunchScreen` holding a `DraftSetupPane(showPicks=false)` and a `WinstonSetupController`. Its starter creates the game and runner and opens `WinstonDraftScreen`.
*   **New** `forge-gui-mobile/src/forge/screens/limited/WinstonDraftScreen.java`: the pile screen, an `FScreen` that implements `WinstonDraftView`. Layout: on a wide screen, the evaluated pile as a scrollable card grid on the left and the other piles as a rail of face-down stacks (count badge and label) on the right, with the deck count and a log below. On a narrow screen the rail becomes a strip above the grid. Take and Pass buttons are attached to the evaluated pile. It receives events on the worker thread and marshals them with `FThreads.invokeInEdtLater`. When the draft finishes it opens `FDeckEditor` with `EditorConfigWinston` and the human's deck group, and shows the unlimited-lands page described below.
*   **Modify** `forge-gui-mobile/src/forge/screens/home/NewGameMenu.java` (lines 23-32): add a Winston entry that opens `NewWinstonScreen` (`lblWinston` for the label). Adding an entry is safe for the stored menu preference. Do not rename existing entries.
*   **New** `forge-gui-mobile/src/forge/screens/limited/LoadWinstonScreen.java`, modelled on `LoadDraftScreen.java`, listing `FModel.getDecks().getWinston()` through `DeckProxy.getWinstonDecks`. **Modify** `forge-gui-mobile/src/forge/screens/home/LoadGameMenu.java` to add the entry.
*   **Modify** `forge-gui-mobile/src/forge/screens/match/winlose/ViewWinLose.java` (line 121): add `Winston` to `case Draft, CommanderDraft, Sealed:` after reading what that case does.
*   **Modify** `forge-gui-mobile/src/forge/deck/FDeckEditor.java` (around `EditorConfigWinston`, line 342, and `showAddBasicLandsDialog`, line 670): make the Winston editor config offer basic lands without a count limit and in every art style. The adventure mode editor's infinite land source is the model; the difference is that Winston does not restrict the style. This is read first and the route recorded in the pull request.

### Step 8: Documents and tickets

*   **Modify** `CLAUDE.md`: the table of draft screens gets a row for Winston on each screen, and the line about the shared controller mentions `PackRows` and the Winston controllers.
*   **Modify** `docs/designs/draft-setup-flow.md`: goal G12 and the non-goal at line 111 say Winston keeps the old factories and its setup rules are deferred. Update both to say Winston has its own design (`docs/designs/winston-draft.md`) and reuses the extracted `PackRows`.
*   **Modify** `docs/designs/SITEMAP.md` if it exists (it does not today; no change).
*   **Delete** `egm-tickets/02-winston-pile-ui.md` (done by this design) and remove its row from `egm-tickets/README.md`. **Modify** `03-winston-ai-pacing.md`, `15-ai-training-infrastructure.md` and `16-draft-match-modes.md`: set each `## Status` to point at this design and record what it settles (pile UI done in this design; pacing is a runner delay; the `PileChooser` interface exists for ticket 15; ticket 16 still owns free-for-all and Two-Headed Giant).
*   **Modify** `egm-tickets/README.md`: no change expected.

### Verification

1.  Step 0 test fails or documents the defects on the old code (both defects reproduced).
2.  Full build: `mvn -q -DskipTests install` from the repository root, including the mobile modules.
3.  `mvn -pl forge-gui-desktop,forge-gui -am test -Dtest='*Should,*Test'` for the new and changed classes, plus `BoosterDraftTest` and the setup-flow tests.
4.  `WinstonDraftRealDataTest` prints the pool sizes for 2, 4 and 8 seats; record them in the pull request. If an 8-seat pool is too thin for a deck, adjust `WinstonDeckBuilder` before merging.
5.  Play one full draft through on each screen (setup, draft, deck editor, gauntlet match). Re-run `hugh_ignore_install.sh` first so the mobile and desktop jars are current.
6.  Record build times for the 2-seat default and the 8-seat, 12-row worst case in the pull request description.

### Landing as stacked commits, and rollback

*   One pull request, one commit per step, in step order.
*   **Step 0** is committed before any other change, so the defects are shown on unchanged code.
*   **Step 1** must change no behaviour: its test is that the existing setup tests pass untouched.
*   **Steps 2 to 5** add code that nothing in the app calls yet. The old engine stays until Step 6, so each commit leaves the app working.
*   **Step 6** is the commit that changes what a desktop user sees, and deletes the old engine. **Step 7** is the same for adventure classic. Reverting either leaves the other working.
*   Rollback: revert Steps 6 and 7 to hide the screens. The engine, the controllers and the new setup classes can stay, since nothing else calls them. Saved decks written by the new code (one AI deck per other seat) are still loadable by the old code, which reads only the first AI deck.
