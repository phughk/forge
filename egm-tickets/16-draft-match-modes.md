# Ticket 16: Draft match modes (gauntlet, free-for-all, Two-Headed Giant)

Run `/egm:egm-brainstorm` with the following concept. It applies to every draft mode (booster draft, Winston and later modes), so do it after the Winston draft design.

## Concept

After a draft, the player plays a match with the deck they built against the AI decks from the same draft. Today that is one opponent, or a gauntlet. I want more ways to play the drafted decks:

- **Gauntlet:** play each AI deck in turn. This is the first version and exists already (`LimitedMatch.launchGauntlet`).
- **Free-for-all:** one game with three or more players, each with their own drafted deck.
- **Two-Headed Giant:** two teams of two, with shared life and turns. The player is paired with an AI seat. I am especially interested in this one.

## Starting points in the code

- `forge-gui/src/main/java/forge/gamemodes/limited/LimitedMatch.java` (`getAiDecks`, `launchGauntlet`, `startMatch`)
- `forge-gui-desktop/.../home/sanctioned/CSubmenuDraft.java` and `CSubmenuWinston.java` (opponent choices)
- Mobile: the draft load screens in `forge-gui-mobile/src/forge/screens/limited/` and `forge-gui-mobile/src/forge/screens/home/`
- How Forge starts team and multiplayer games: look at `GameType`, `RegisteredPlayer` and the constructed lobby's team options before deciding anything.

## Questions to drill into

- Does the game engine already support Two-Headed Giant rules (shared life, team turns, combined attacks)? If not, how big is that work, and is it a game-rules ticket of its own?
- Where does the team pairing come from: the player picks a partner deck, or it is random?
- How does the number of AI decks from the draft (pod size minus one) limit each mode? Free-for-all and 2HG need 2 and 3 opponent decks at least.
- Do these modes need new lists of saved results, or do they reuse the draft's deck group?
- Both screens: desktop opponent choices, and the adventure classic equivalent.

## Likely objections to prepare for

- Two-Headed Giant is a rules-engine feature, not a draft feature. If it is missing, this ticket may shrink to "enable it where it exists".
- AI quality in team and free-for-all games may be poor, which makes the mode feel worse than a gauntlet.

## Status

Not started. Raised during the Winston draft brainstorm (2026-12-15). Winston saves one AI deck per other seat (`WinstonDraftController.finishedGroup`), so a free-for-all or Two-Headed Giant match can use the same deck group; today only the gauntlet is wired.
