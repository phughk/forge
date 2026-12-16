# EGM tickets: draft overhaul

Each file in this directory is a self-contained prompt for one `/egm:egm-brainstorm` session. Start each session with a clear context, paste the file's contents (or tell Claude to read it), and run `/egm:egm-brainstorm`.

The tickets come from one large request that was split because it covers several separate projects. Take them in order. Later tickets assume the decisions made in earlier ones.

| # | Ticket | Why this position |
|---|--------|-------------------|
| 01 | [Draft setup flow](01-draft-setup-flow.md) | Every mode needs it, and it is the stated main annoyance |
| 03 | [Winston AI pacing and visibility](03-winston-ai-pacing.md) | Depends on the pile UI |
| 04 | [Shared draft-mode structure](04-draft-mode-framework.md) | Decide after seeing what Winston needed |
| 05 | [Grid draft](05-grid-draft.md) | New mode |
| 06 | [List-based draft](06-list-draft.md) | New mode, needs a real-time decision |
| 07 | [Auction draft](07-auction-draft.md) | New mode, needs an AI valuation decision |
| 10 | [Custom booster types and presets](10-custom-booster-types.md) | Tabled from 01; needs the pack rows first |
| 11 | [Per-pack pick counts](11-pick-rules-per-pack.md) | Tabled from 01; reworks `DoublePick`, touches the network host |
| 12 | [Pod size and mixed rows](12-pod-size-and-mixed-rows.md) | Tabled from 01; do with or right after 01 |
| 13 | [Mobile setup screen](13-mobile-setup-screen.md) | Tabled from 01; desktop ships first |
| 14 | [Network, Quest and Adventure callers](14-network-quest-adventure-callers.md) | Tabled from 01; old factories stay as adapters until then |
| 15 | [AI training infrastructure](15-ai-training-infrastructure.md) | Training data, reinforcement learning, selectable AI. Must come before 17 to 19. Touches the same AI classes as 03 and 07 |
| 16 | [Draft match modes](16-draft-match-modes.md) | Gauntlet, free-for-all and Two-Headed Giant after any draft; after the Winston design |
| 17 | [Draft AI models](17-draft-ai-models.md) | First model ticket. Needs 15 |
| 18 | [Deck-building AI models](18-deck-building-ai-models.md) | Needs 15, and shares decisions with 17 |
| 19 | [Duel AI models](19-duel-ai-models.md) | Lower priority. Needs 15 |
| 20 | [Draft seat seam](20-draft-seat-seam.md) | Work ticket. Done first: lets any draft seat be an AI, per seat. Part of 15 |
| 21 | [Training determinism](21-training-determinism.md) | Nice to have. Gates golden-log tests |
| 22 | [Headless throughput](22-headless-throughput.md) | Deferred until 15 has a runner |

Tickets 08 and 09 are raw notes, not yet written as prompts.

## Questions asked but not yet answered

These were asked in the first brainstorm session. Answer them in whichever ticket they affect.

1. Which pain point hurts most today: the setup flow or Winston?
2. Desktop (Swing) only, or also mobile/Adventure (libGDX)?
3. Solo against AI only, or also network drafts (`forge-gui/.../net/draft/BoosterDraftHost.java`)?
4. How much of the AI's reasoning should be visible?
5. Which booster formats matter: cube, set boosters, custom slot counts? Saved presets?
6. Grid size, player count, auction tie and bid rules.
7. What is the exact click path today that makes the user give up?
8. How will success be measured?

## Rules every session must follow

- Write the output to `concepts_brief.md`, not to chat.
- Stress-test the idea. Do not agree by default.
- Plain English, no promotional adjectives.
- Do not start the Goldfish review until the user confirms the anchored hypothesis.

## Code map (verified 2026-12-14)

Shared engine, `forge-gui/src/main/java/forge/gamemodes/limited/`:
`BoosterDraft`, `BoosterDraftAI`, `WinstonDraft`, `WinstonDraftAI`, `LimitedPoolType`, `CustomLimited`, `DraftPack`, `LimitedPlayer`, `LimitedPlayerAI`, `IBoosterDraft`.

Network: `forge-gui/src/main/java/forge/gamemodes/net/draft/BoosterDraftHost.java`.

Desktop (Swing), `forge-gui-desktop/src/main/java/forge/screens/`:
`home/sanctioned/VSubmenuDraft`, `CSubmenuDraft`, `VSubmenuWinston`, `CSubmenuWinston`, `deckeditor/controllers/CEditorDraftingProcess`, `CEditorWinstonProcess`.

Mobile (libGDX), `forge-gui-mobile/src/forge/screens/limited/`:
`NewDraftScreen`, `DraftingProcessScreen`, `NetworkDraftingProcessScreen`.

## Status

Ticket 01 is designed in `docs/designs/draft-setup-flow.md`, which also covers parts of tickets 10, 11 and 12. Ticket 14 gains two items from it. See each ticket's Status section.
