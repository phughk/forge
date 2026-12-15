# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

Forge is a Java Magic: The Gathering rules engine (a fork of Card-Forge/forge). Remotes: `upstream` is Card-Forge, `origin` is the user's fork. `master` mirrors `upstream/master`; the user's own work lives on `master-edit`.

## Build and test

Needs JDK 17+ and Maven (no wrapper).

```
mvn -U -B clean -P windows-linux install -DskipTests   # full build (drop -DskipTests to run tests)
mvn -B clean test                                      # what CI runs (under Xvfb on Linux)
mvn -pl forge-gui-desktop -am test -Dtest=ClassName -Dsurefire.failIfNoSpecifiedTests=false   # one class (ClassName#method for one method)
```

- Tests are TestNG. Almost all live in `forge-gui-desktop/src/test` (game simulation tests extend `BaseGameSimulationTest`); a few are in `forge-game`, `forge-gui`, `forge-gui-mobile` and `forge-launcher`.
- Checkstyle runs in the `validate` phase and fails the build on unused or redundant imports, test sources included.
- `CardScriptLinterTest` lints scripts in `forge-gui/res`. CI only fails a PR on card-script lines it changed.
- Shared code also runs on Android, so avoid Java APIs Android lacks (for example `StringBuilder.isEmpty()`).
- Running the app: `forge-gui-desktop` builds the Swing client (`forge.sh`); `forge-gui-mobile-dev` builds the libGDX desktop launcher (`forge-adventure.sh`). Both are templates under `src/main/config/` that Maven fills into the built jar's folder.

## Architecture

Maven modules, in dependency order:

- `forge-core`: card, deck and edition data, shared utilities.
- `forge-game`: the rules engine (zones, abilities, triggers, combat, replacement effects).
- `forge-ai`: computer opponent logic.
- `forge-gui`: UI-independent game modes (limited, quest, adventure, network play) plus `res/`: card scripts (`res/cardsfolder`), editions, translations.
- `forge-gui-desktop` (Swing) and `forge-gui-mobile` (libGDX, shared by `forge-gui-mobile-dev` for desktop and `forge-gui-android` / `forge-gui-ios` for devices): the views.

The rule that matters most: game-mode logic goes in `forge-gui` behind interfaces the views implement, so desktop and mobile share one implementation. A feature that exists on both UIs needs both views updated; the draft screens below are the worked example.

Other directories: `forge-launcher` and `forge-installer` (distribution), `forge-lda`, `forge-scryfall-uuid-map` (tooling), `adventure-editor`, `docs/` (wiki sources, synced to the GitHub wiki), `egm-tickets/` (ordered work tickets for the draft overhaul; see its `README.md`).

## Project conventions (from CONTRIBUTING.md)

- Keep changes small and single-purpose, reuse existing code before adding parallel systems, and fix root causes.
- Keep code comments short and about non-obvious constraints only. Don't describe the change in a comment.
- Add the fewest tests that protect behavior a player would notice: fast, deterministic, no sleeps or full games, added to existing test classes. No tests for card-script-only changes.
- Run the change in the app before calling it done.

## There are two draft screens

Booster draft setup exists twice, in two separate UIs. A change to "the draft screen" must say which one, and usually needs both.

| Screen | Where | Code | Launched by |
| --- | --- | --- | --- |
| Desktop | Sanctioned > Booster Draft | `forge-gui-desktop/.../screens/home/sanctioned/` (`VSubmenuDraft`, `CSubmenuDraft`, and the setup panel `VDraftSetupPanel` / `CDraftSetupPanel`) | `forge.sh` (`forge-gui-desktop` jar) |
| Adventure "classic" mode | New Game > Booster Draft | `forge-gui-mobile/src/forge/screens/limited/NewDraftScreen.java` (libGDX) | `forge-adventure.sh` (`forge-gui-mobile-dev` jar) |

Both screens show the same setup (pod size, mixed set and cube pack rows, pick count per row, fill menu) and share one controller, `forge.gamemodes.limited.setup.DraftSetupController` in `forge-gui`, which talks to its view through `DraftSetupView`. Only the views differ:

- Desktop: `VDraftSetupPanel` (Swing), started from `CSubmenuDraft.startDraft`.
- Adventure classic: `NewDraftScreen.SetupPane` (libGDX), started from `NewDraftScreen.startDraft`.

Put logic in the controller or the model (`forge.gamemodes.limited.setup`, no Swing or libGDX imports) and keep the two views thin, so a change lands on both screens. When testing a draft change in the app, check which jar you launch.

Winston draft is on both screens too, from the same shared pieces:

| Part | Where |
| --- | --- |
| Setup (pack rows, pod 2 to 8, no picks) | `WinstonSetup` and `WinstonSetupController` in `forge-gui`, over the shared `PackRows`; the desktop screen is `VSubmenuWinston` with `VDraftSetupPanel`, adventure classic is `NewWinstonScreen` with `DraftSetupPane` |
| Rules and AI seats | `forge.gamemodes.limited.winston` in `forge-gui`: `WinstonGame`, `WinstonRunner`, `WinstonSession` |
| Draft table | `WinstonDraftController` in `forge-gui` drives a `WinstonDraftView`: `CEditorWinstonProcess` and `VWinstonPiles` on desktop, `WinstonDraftScreen` on adventure classic |

Design: `docs/designs/winston-draft.md`.

## Documentation

Draw diagrams in markdown files (docs, designs, tickets) as mermaid code blocks (a fenced block starting with `mermaid`), not as ASCII art. Use `flowchart`, `sequenceDiagram` or `stateDiagram-v2` as fits.

## Brainstorm and draft files

`/egm:egm-brainstorm` writes `concepts_brief.md` and `/egm:egm-draft` writes `design_draft.md` into the working directory. They are working files, not deliverables. When committing, check for them:

- If the content is still needed, move it to its home, usually `docs/designs/<name>.md` or the matching ticket in `egm-tickets/`, and delete the working file.
- If it is no longer needed, delete it. Do not commit it from the repository root.
- `concepts_brief*.md` and `design_draft*.md` are in `.gitignore`, so a stray copy is not committed by accident.

## Branches

`master-edit` is the primary branch for edits in this repository. Merge every commit into it, from any branch or worktree, so nothing is lost. Do not leave work only on a feature branch or a worktree branch.
