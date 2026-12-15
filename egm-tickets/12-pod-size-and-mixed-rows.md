# Ticket 12: Pod size, land set and AI rankings with mixed pack rows

Run `/egm:egm-brainstorm` with the following concept. Do this together with, or right after, ticket 01.

## Concept

When all packs come from one set, the draft takes its pod size (and double-pick rule) from that set's edition data. Ticket 01 lets each pack row use a different set or cube. Then nothing says which pod size applies. The same holds for the basic land set the AI decks use and for the card rankings file the AI uses.

## Decisions already taken

- **Pod size is a field on the setup screen**, shown next to the total ("N cards, K picks each, P players"). The user can change it.
- **Default pod size:** the recommended size of the first row's set if that row is a set, otherwise 8. A cube row uses the `NumPlayers` of the cube file if it has one.
- **Range:** 2 to 8, as `setPodSize` caps it today. Do not raise the cap in this ticket.
- **Pod size is an input to validation.** It decides how many packs of each row are needed, so it is checked together with the pool at confirm.
- **Land set:** taken from the first row's source (set, or the cube's `LandSetCode`), falling back to a random set that has all basic lands, as `Full` does today. The user can change it. Stop using the static global arrays `IBoosterDraft.LAND_SET_CODE` and `CUSTOM_RANKINGS_FILE` as the place of record. Store both on the draft object, and set them only after a successful build.
- **AI rankings:** taken from the first row's source (cube `CustomRankings` file, or the default). Mixed rows use the first row's file. Per-pack rankings are out of scope.
- **Fix the likely bug at `BoosterDraft.java:328` first.** `createDraft(..., boosters, numPlayers)` reads `numPlayers` and then calls `setPodSize` with the edition's recommended size, so the caller's choice is ignored. Two reviewers noticed it and nobody ran it. Write a test that shows it before changing it.

## Starting points in the code

- `BoosterDraft.java`: `setPodSize`, lines around 193-203, 318-331, 124-125, 212-213, 579-580
- `DraftOptions.getRecommendedPodSize`, `getMaxPodSize` (`setPodSize` does not check the max today)
- `CustomLimited` (`numPlayers`, `landSetCode`, `customRankingsFile`)

## Questions to drill into

- Should a pod size above the set's maximum be a warning or a block?
- Does a smaller pod change how many cards each player ends up with, and does the screen show it?

## Likely objections to prepare for

- Static globals are read by AI deck building. Moving them to the draft object touches every reader. List the readers first.

## Status

Covered by `docs/designs/draft-setup-flow.md`: pod size 2 to 8 as a field with a default and a one-line note when it changes, the land set and rankings rule, and mixed set and cube rows (up to 12). Check the design before reopening any of the decisions above.
