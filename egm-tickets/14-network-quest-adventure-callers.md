# Ticket 14: Network, Quest and Adventure callers of the draft factories

Run `/egm:egm-brainstorm` with the following concept. Do this after ticket 01 has shipped on desktop.

## Concept

Ticket 01 replaces the pool-type chooser with a setup screen that builds packs from rows. Other code calls the old factories, `BoosterDraft.createDraft` and `createDraftForNetwork`, with a `LimitedPoolType`. This ticket decides how network drafts, Quest events, Adventure events and sealed use the new model.

## Decisions already taken

- **First release leaves them alone.** Ticket 01 keeps the old factories as thin adapters, so these callers run unchanged. Nothing here blocks ticket 01.
- **Network: the host builds the packs and sends them.** The host builds from the same rows and validator. Clients receive the built packs, not the rows. This gives one place that fails and one source of truth for stock cubes. The host logs the resolved config at draft start, and clients receive enough to show it.
- **Sealed adopts the shared pack list** (default 6 boosters), after ticket 01 is stable.
- **Quest and Adventure** keep their own event definitions, and call the new builder through an adapter, not through the screen.
- **Chaos, Block and Import** (old pool types) become "Fill rows with..." shortcuts on the setup screen, not separate paths. If one cannot be a shortcut, drop it explicitly and say so in release notes.
- **Conspiracy.** The draft log and the network gate for Conspiracy (`BoosterDraft.java` around lines 135-142) move to a row or draft property so they survive.

## Starting points in the code

- `forge-gui/src/main/java/forge/gamemodes/net/draft/BoosterDraftHost.java`
- Callers: `CLobby.java:316`, `OnlineLobbyScreen.java:258`, `QuestEventDraft.java:642`, `AdventureEventData.java:163`, `CSubmenuWinston.java:106`, `SealedCardPoolGenerator.java:77`
- `ChaosBoosterSupplier` (reads only the Draft template), `WinstonDraft.initializeWinstonDraft` (strips basic lands, so the generic type's land slot is dropped there)

## Questions to drill into

- Does the network protocol need a version bump so old clients are refused with a clear message?
- Which of Chaos, Block and Import cannot be a row-fill shortcut?
- `CSubmenuWinston.java:106` calls `LimitedPoolType.values()` and offers the non-draftable Prerelease type. Fix it in this ticket or in the Winston tickets?

## Likely objections to prepare for

- About 14 files reference `LimitedPoolType`. A change that touches all of them is hard to review. Split it by caller.
- Multiplayer regressions are hard to test without a second client.

## Status

`docs/designs/draft-setup-flow.md` leaves these callers unchanged. Two items now belong here: the network event still carries `DoublePick`, so its tag, view and `NetworkEventView.serialVersionUID` move to `PickRule` in this ticket (with `DraftPicksSelector` and `CLobby`); and the static factory `BoosterDraft.createDraft(LimitedPoolType, CardBlock, String[], Integer)` ignores the caller's `numPlayers` when it differs from the recommended pod size (it calls `setPodSize(getRecommendedPodSize())`).
