# Notes for Claude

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
