# Draft setup flow: pack rows for booster draft

*   **Author:** Hugh Kaznowski
*   **Ticket:** `egm-tickets/01-draft-setup-flow.md`
*   **Status:** Draft
*   **Date:** 2026-12-14

--------------------------------------------------------------------------------

## Overview

Starting a booster draft in the Forge desktop app takes a chain of separate dialogs, and most of the draft's shape is fixed by the first choice in that chain. This design replaces the chain with one setup panel inside the existing Draft submenu. The panel holds a list of pack rows. Each row describes one pack: where its cards come from (a set or a cube), what kind of booster it is (play, draft, digital, mystery, playtest, set, collector, or a generic layout), and how many cards a player picks each time that pack reaches them.

The panel shows a ready default as soon as the Draft submenu opens: 3 play boosters of the newest released set. Changing the set or booster type on a row changes the same field on the rows below it, until that field is set by hand on a row. Packs are built when the user confirms, and a draft that cannot be built is blocked with a list of reasons.

The first release covers the desktop booster draft only. Custom booster types, mobile, and the network, Quest, Adventure and sealed entry points follow in later tickets (see Non-Goals). The Detailed Implementation Plan at the end of this document gives the build steps, Implementation Step 0 to Implementation Step 7.

## The Problem

Today the desktop booster draft starts like this (`CSubmenuDraft.setupDraft`, `CSubmenuDraft.java:154`):

1. Open the Draft submenu, which lists finished draft decks.
2. Click "Build deck".
3. Choose a pool type in a modal: Full, Block, Fantasy Block, Custom, Chaos or Import (`LimitedPoolType`).
4. Answer a second chain of modals that depends on the pool type, all raised from inside `BoosterDraft.generateProduct` (a block, a set combination, a cube file, a Chaos theme, or a CubeCobra URL).
5. Choose a pick rule in `DraftPicksSelector`.

The pool type decides things the user does not think of as one choice. Full draft uses a fixed 3 packs of the generic 10 common, 3 uncommon, 1 rare or mythic, 1 land layout (`BoosterDraft.java:119-123`). Block draft takes its pack count from the block (`getCntBoostersDraft()`). Neither lets the user change the pack count, the booster layout or the set per pack. A cube draft can set these, but only through a hand-written `.draft` file (`CustomLimited.parse`).

Three further problems sit behind the screen flow:

*   **Booster data has the wrong label.** 22 edition files, from Murders at Karlov Manor (2024-02-09) to Star Trek (2026-11-13), store a 14-card booster under the key `Booster=` (checked by summing the slot counts in each file). 21 of them are play boosters. The 22nd, Alchemy Murders at Karlov Manor, is an online Alchemy product (see Background and Terminology). The loader files every `Booster=` line as "Draft" (`CardEdition.java:862-873`). Play and draft boosters are different products, and nothing in the data says which one a set holds.
*   **A pack can be built wrong without an error.** `PrintSheet.random` pads a short sheet with duplicates (`PrintSheet.java:138-145`). `UnOpenedProduct` throws only when a sheet is completely empty (`UnOpenedProduct.java:87`). A card that matches two slots can be drawn twice in a "each card once" cube, because each slot string has its own sheet and a drawn card is removed only from its own sheet. There is no feasibility check and no test.
*   **The pick rule is one value for the whole draft.** `DraftOptions.DoublePick` has four values, is set once from the first set, and one line (`BoosterDraft.java:511`, `draftedThisRound % 2 == 1`) limits it to two picks.

## Background and Terminology

This section explains the words the rest of the document uses. Nothing here is a decision.

**How to read the document.** "Author decision" marks a choice that the author, Hugh Kaznowski, made at a gate during drafting. "The brief" is `concepts_brief.md`, the brainstorm summary written before this design; its section 2.2 holds objections from fresh-context reviewers (called Goldfish reviewers in the EGM process) and 2.1b holds research results. "Ticket N" is a file in `egm-tickets/`, the project's own planning notes:

| Ticket | Title |
| --- | --- |
| 01 | Draft setup flow and booster configuration (this design) |
| 03 | Winston AI turn pacing (the Winston draft itself is designed in [winston-draft.md](winston-draft.md)) |
| 04 to 07 | Shared structure for draft modes; Grid draft; List-based draft; Auction draft |
| 10 | Custom booster types, slot filters and presets |
| 11 | Per-pack pick counts and the pick rule model |
| 12 | Pod size, land set and AI rankings with mixed pack rows |
| 13 | Mobile adoption of the draft setup screen |
| 14 | Network, Quest and Adventure callers of the draft factories |

**Draft words.**

*   **Pod and seat.** A pod is the group of drafters, from 2 to 8. A seat is one drafter's place in it.
*   **Pack.** One booster being drafted. **Round.** One row of the setup: every seat opens one pack of that row, and the round lasts until those packs are empty. Three rows make three rounds, and a pod of 8 opens 8 packs per round, so the default draft has 3 x 8 = 24 packs.
*   **Pass.** The pack in front of a seat. A seat's pass 0 in a round is the pack it opened itself, and pass 1 is the pack that arrives from its neighbour next. The pick rule says how many cards a seat takes on each pass.
*   **Lap.** One trip of a single pack around every seat of the pod.
*   **Cube modes.** The panel and the goals use the labels "each card once" and "every listed copy". "Stock" and "infinite" are shorthand for the same two modes in the Technical Plan.
*   **Pick count and pick rule.** The pick count is how many cards a seat takes each time a pack reaches it. A `PickRule` holds two numbers, the count on pass 0 and the count on later passes. Pick-2 is (2, 2). `FIRST_PICK`, used by Double Masters and Double Masters 2022, is (2, 1): two cards on pass 0, one on every later pass.
*   **Example.** In pick-2 at a pod of 8, one lap takes 8 x 2 = 16 cards from a pack, which a 14-card pack cannot give. That is the pack-size warning. In `FIRST_PICK` one lap takes 8 + 1 = 9 cards (the opener's extra card), so the same pack passes.

**Booster products.** A product is one kind of pack a set can define. The edition files store each product as a layout of slots (below).

| Product | What it is | Where it appears |
| --- | --- | --- |
| Draft | The traditional pack, usually 15 cards: commons, uncommons, one rare or mythic and a land. | Most older editions. Today the loader gives this name to every `Booster=` line. |
| Play | A 14-card pack with a `Wildcard` slot, sold from 2024 on. | 21 edition files, from Murders at Karlov Manor to Star Trek. |
| Digital | A pack of an online-only Alchemy set, with an `Alchemy` slot. | 10 files. One of them, Alchemy Murders at Karlov Manor, has 14 cards like a play booster, which is why 22 files have a 14-card pack and 21 are Play. Digital is defined by the `Alchemy` slot, not by `Type=Online`: Through the Omenpaths is online with 14 cards and no `Alchemy` slot, so it is Play. |
| Mystery, Playtest | 20 cards from named print sheets; 7 cards. | One file each (Mystery Booster Commander Edition, The Zeta Set). |
| Set, Collector | Other products an edition can define with `SetBooster=` and `CollectorBooster=`. | `SetBooster=`: 0 files. `CollectorBooster=`: 1 file (Strixhaven School of Mages). |
| Generic | A layout the draft builds itself: 10 common, 3 uncommon, 1 rare or mythic, 1 land. | Offered for any set, never for cubes. |

The 33 edition files that get a `BoosterType=` line are 21 Play, 10 Digital, 1 Mystery and 1 Playtest.

**Slots and sheets.** A booster layout is a list of slots. Each slot gives a count and a name, for example `6 Common, 1 Common-Guest, 1 Alchemy, 3 Uncommon, 1 RareMythic, 1 FullArtLand, 1 Wildcard, 1 Wildcard+` in Alchemy Bloomburrow (a trailing `+` means the card is foil). A sheet is the list of cards a slot may draw from, and an eligible card is a card on that sheet. For a set, the sheets come from the edition's own data. For a cube, the layout comes from the cube's `.draft` file: `Booster: 15 Any` is one slot whose sheet is the whole cube, and the one rarity cube has four slots (`Rare`, `Mythic`, `Common`, `Uncommon`) that cannot overlap. A slot can be short when its sheet holds fewer distinct cards than the slot needs for one pack. The old generator then pads with duplicates, and the new builder reports a problem. In "each card once" (stock) mode all packs of a cube also share the sheet, so a card used in one pack is gone for the others. A card here means one entry of the cube's file, a name with its printing, so two printings of one name are two cards.

**Template lookups.** The edition data stores each product under a name. Three lookups find one, and they differ only for a set with no Draft product, such as Star Trek, which has only Play:

| Call | Star Trek (Play only) | A set with a Draft product | Used by |
| --- | --- | --- | --- |
| `getBoosterTemplate("Draft")` | none | the Draft product | explicit asks for a draft booster |
| `getBoosterTemplate()` and `hasBoosterTemplate()` (the draftable template) | Play | the Draft product | the new panel, the newest-set rule, `CAN_MAKE_BOOSTER` |
| the global booster map under the plain set code | Play | the Draft product | `CardBlock`, `MetaSet`, sealed, Quest, Adventure, `FatPack`, `BoosterBox` |

Every real product also sits in the global map under the set code plus its name (`<code>Play`).

--------------------------------------------------------------------------------

## Goals

*   **G1. One setup panel in the Draft submenu** replaces the "New Booster Draft Game" button, the pool-type chooser and the per-type modals for desktop booster draft (author decision: the rows live inside the submenu, not in a separate screen or behind a preference). The old chooser leaves the UI but stays in code for the old factories. The submenu then has two start actions with different meanings: "Start draft" in the new panel begins drafting, and "Start match" plays a finished draft deck against AI opponents. Both are labeled by what they do, and the panel and the deck list share the submenu's height. The pack-row table has a maximum height of about four rows and scrolls inside it when there are more (author decision), so the finished-deck list, the opponent options and the Start match button keep their place.
*   **G2. A one-action default.** When the Draft submenu opens, the panel already holds 3 play boosters of the newest past-dated Core or Expansion set that has a booster template (Star Trek, 2026-11-13, as of 2026-12-14; tests fix `today`). The user starts the draft with one click on Start and no other input. Where the set has no play booster, the row falls back to draft, then to whatever the set defines, then to the generic layout.
*   **G3. Pack rows.** The user can add and remove rows, up to 12, so the pack count is not fixed at 3. Each row has a source (a set or a cube), a booster type and a pick count. One source per row.
*   **G4. A cascade per field, for set and booster type.** A new row copies the row above it. Changing the source (set or cube) or the booster type on a row changes the same field on the rows below it, until a row has that field set by hand. A field set by hand is marked (with a symbol, not colour alone) and is kept when rows above change. Each manual field has a "follow row above" control. The pick count is not part of the cascade (author decision, see G7).
*   **G5. Booster types.** A set row offers the booster types its edition defines (play, draft, digital, mystery, playtest, and set or collector where defined; today no file defines a set booster and one defines a collector booster). A generic 10/3/1/1 layout is offered for every set (not for cubes, see below), marked "generic". The set picker lists only sets with booster data by default, with a control to show all sets. A cube row has one booster type: the layout from the cube's own `.draft` file (for example "15 any"), shown read-only. The generic layout and the play, draft, set and collector types are not offered on cube rows in the first release. A set row below a cube row that follows the row above still takes the booster type from above the cube (see `resolve()`). All 96 shipped cube files carry a `Booster:` line.
*   **G6. Booster products carry their own names.** A `BoosterType=<name>` line in an edition file names the product that its `Booster=` line describes (author decision: boosters of a different type get an appropriate name). A missing line means Draft. The names are **Play**, **Digital**, **Mystery** and **Playtest**; the 33 files and the rule for each are in Technical Plan section 1. The type name shows in pack names and pickers, so "Star Trek Play" replaces today's mislabeled "Star Trek Draft". "The booster to draft" is looked up separately from a product's name (author decision): `CardEdition` keeps it in its own field, and the plain set code keeps resolving for every existing caller (the lookups are compared in Background and Terminology).
*   **G7. Per-pack pick counts.** Each row has a pick count: the number of cards a player picks each time that pack reaches them. The dropdown offers 1, 2, 3, 4 and "2 on first pick, then 1" (`FirstPick`, used by Double Masters and Double Masters 2022; author decision). A count never inherits from another row: it is set by hand on its row (marked, with a "use set default" control) or it is that row's own set default at the current pod size. The default recomputes when the pod size changes (for example 2 at a pod of 4 and 1 at a pod of 8 for Marvel's Spider-Man), and a hand-set count stays as it is. The pack-size check counts "2 on first pick, then 1" as pod + 1 cards per lap. There is no "apply to all rows" control in the first release, so pick-2 on every row takes one edit per row. How the edition files' values convert is in Technical Plan section 2.
*   **G8. Pod size.** The screen has a pod size field. Its default is the first row's recommended pod size (4 for Marvel's Spider-Man, Teenage Mutant Ninja Turtles and Through the Omenpaths, otherwise 8, or the cube file's `NumPlayers`). The range is 2 to 8. A hand-set pod size carries the same "set by hand" marker as other fields, and when an edit changes the default pod size (for example changing row 1 to Spider-Man), a one-line note says so. A total line shows "P packs, C cards each, picks K1 / K2 / ..., pod of N", with one pick count per row where rows differ, for example "3 packs, 14 cards each, picks 2 / 2 / 1, pod of 4". A pick count applies to a pass, and pass 0 is the pack a seat opened itself (see Background and Terminology).
*   **G9. Stock and infinite cubes.** Stock or infinite is one setting per cube within a draft (author decision), not a field on each row. A cube is either "each card once" (stock) or "every listed copy" (infinite). The default follows the cube file's `Singleton` flag (author decision): `Singleton:True` opens as "each card once" (every shipped cube file sets it) and `Singleton:False` opens as "every listed copy". The user can change it per cube. The panel shows the setting in a "Cubes in this draft" strip below the rows, one line per cube, and cube rows show it read-only. It is not part of the cascade, so editing one row can never change another row's field. In stock mode, a card used in one pack is not available to another, across all slots and all rows that use that cube. A card is one entry of the cube's file (name and printing, with its listed quantity), as the existing stock mode counts it. A cube used in two rows therefore cannot be stock in one row and infinite in the other. A cube's entry exists while at least one row uses it. Removing the last row that uses a cube deletes the entry, and adding the cube again starts from the file's `Singleton` default. Choosing a cube for row 1, or importing one, also sets the row count from the cube file's `NumPacks` (decision: the cube's own pack count is honoured, as the old custom path does, and as `NumPlayers` sets the pod). It applies once, when the cube is chosen: rows are added (each copies the row above) or removed from the end, and a one-line note names the change and any removed row that had a hand-set field. Rows the user adds or removes afterward are never overridden.
*   **G10. Validation when the user confirms.** All packs are built at that point. If the pool cannot fill a booster, Start is blocked and every problem is listed together, by row and slot, with the count needed and the count available. A short slot is reported and never padded with duplicates (for sets too: before merge, a test runs the check over every edition with a draftable template), and in "each card once" mode no card appears twice across all packs and rows that use the cube. A pack too small for the picks (the picks taken in one lap exceed its cards) is only a warning: Start becomes "Start anyway". While the user edits, the total line shows an advisory estimate for stock cubes ("needs 480 cards, cube has 360"); nothing is built until Start. How the check works, and the one case where it can reject a valid setup, are in Technical Plan section 2.
*   **G11. Fill actions.** "Fill rows with Chaos (theme)" draws sets from the same shuffled bag Chaos uses today (every set once before any repeat) and writes them into real rows, with a "Re-roll all" button that redraws every row from the bag. Filled rows have their set marked as set by hand, keep the booster type they inherit, and take their set's own pick default. Re-rolling a single row is not in the first release. "Fill rows with a block" writes the block's sets. Importing a CubeCobra cube creates a cube row.
*   **G12. Other entry points keep the old factories.** Network lobbies, Quest, Adventure and sealed keep working through the old factories, which are not rewired to the new builder. The network event keeps `DoublePick`; its pick-rule tag and view are ticket 14's work. The changes that do reach the old paths are listed under Compatibility in Non-Functional Requirements.
*   **G13. Tests (author decision: pure logic tests plus a few real-data tests).** The cascade, defaults and fills are tested without a card database or GUI. The planner and the loader are tested on real data, with no second card model that could disagree with the generator. The test classes, their modules and database needs are in the Verification Plan.

## Non-Goals

*   **Custom booster types, presets, the slot filter language and the Scryfall subset** (ticket 10). The first release offers set-defined and generic booster types only.
*   **The mobile setup screen** (ticket 13). Mobile keeps the old modals and the shared model lives in `forge-gui` so it can adopt it later.
*   **Rebuilding the network, Quest, Adventure and sealed setup flows** (ticket 14). They use the old factories through adapters, and the network event keeps `DoublePick` (G12).
*   **Setup rules for grid, list and auction** (tickets 04 to 07). The pack rows are shared as `PackRows`; this design defines only the booster draft's mode-specific fields. Winston's setup is in [winston-draft.md](winston-draft.md).
*   **Mixed sources inside one row.** A pack comes from one set or one cube. Mixed packs use different rows.
*   **Changing how the AI picks cards**, except to confirm that it works when asked for 3 or more cards from one pack (ticket 11 covers quality).
*   **Removing `LimitedPoolType`** from the code.

## Open Questions

*   **Saved games and shops (mostly checked).** Quest saves write a booster as its set code only (`QuestDataIO.java:807-812`, attribute `s`), so renaming the type does not break them. Adventure resolves boosters by set code (`AdventureOverrides.java:145-148`) and opens them into cards at once (`CardUtil.java:954-965`, `AdventureEventController.java:172-173`). The Adventure data files name shops (reward type `cardPackShop`), not booster types. The code-only key must keep resolving (`getBoosters().get(code)` is used by `CardBlock.java:287`, `MetaSet.java:171`, `BoosterDraft.java:395`, `SealedCardPoolGenerator.java:217`, `QuestUtilUnlockSets.java:191`, `AdventureOverrides.java:148`, `FatPack.java:35` and `BoosterBox.java:41`), which the plain-code registration in G6 guarantees. Not checked: the format of Adventure player save files, and whether an unopened pack can sit in an Adventure save. Both are checked before Implementation Step 2a merges. If a save stores a booster by template name, Implementation Step 2a is held until the design adds a migration (read `Draft` as the draftable template when loading that save). A search of the repository found no caller of `getBoosterTemplate("Draft")` other than the no-argument method itself (`CardEdition.java:642`), so the shop rename is the only visible effect. The two merge gates in this section are also in the Risks and Mitigations table, with an owner and a state.
*   **Slot names (read, not run).** In all 33 files that mention a `Wildcard` slot, every slot name in `Booster=` is either a built-in name (`Common`, `Uncommon`, `RareMythic`, `Land`, `BasicLand`) or declared in that file's `BoosterSlots=` line with its own section (`Wildcard`, `Common-Guest`, `Common-SDS` and so on). The generator reads those sections through `SealedTemplateWithSlots` and treats a trailing `+` as "convert to foil" (`BoosterGenerator.java:152, 307, 488`), so by reading, no special code is needed for these names; the real-data slot test in G13 is the check that settles it. The loader requirement for these templates is in Technical Plan section 1. One oddity: Star Trek declares `EchoedPair` in `BoosterSlots=` with no `[EchoedPair]` section, and it is not used in its `Booster=` line. Nothing was run through the generator. If a slot name fails in `BoosterTypeTest`, Implementation Step 2a does not merge until the loader or the data is fixed; the fallback is to leave that one file without a `BoosterType=` line.
*   **AI quality at pick-3 and above.** By reading, the AI works for any n; it has not been run at pick-3 or above. Covered by ticket 11.

## Critical User Journeys (CUJs)

### CUJ 1: Start the default draft

*   **Given**: The desktop app is open on a build where Star Trek (2026-11-13) is the newest past-dated Core or Expansion set with a booster template.
*   **When**: The user opens the Draft submenu and clicks "Start draft".
*   **Then**: The panel already showed 3 rows of Star Trek, Play (14 cards), pick 1, pod 8. The draft builds 24 packs (3 packs x 8 seats) up front and the first pack opens. The path is two clicks from the main menu: the submenu, then Start draft.

### CUJ 2: Draft a mixed set with a different pick count

*   **Given**: The default panel is showing.
*   **When**: The user sets row 1 to Marvel's Spider-Man, then sets row 3 to Final Fantasy, then clicks Start draft.
*   **Then**: Row 2 follows row 1 (Spider-Man). Row 3 keeps Final Fantasy and shows the hand-set marker. The pod size is 4 (Spider-Man recommends it), each Spider-Man row shows its own default of pick-2, and Final Fantasy shows pick-1. The total line reads "3 packs, 14 cards each, picks 2 / 2 / 1, pod of 4". The draft starts with a pod of 4.

### CUJ 3: A stock cube is too small

*   **Given**: The user chose Cube Tutor 360 Pauper (360 cards, each card once) in row 1, which keeps the 3 rows, and then added a fourth pack. The total line already reads "needs 480 cards, cube has 360".
*   **When**: The user clicks Start draft.
*   **Then**: Nothing starts. The panel lists one problem: the cube needs 480 cards (4 packs, 8 players, 15 cards) and has 360, with the fixes "use 3 packs", "lower pod size to 6" or "switch to every listed copy". After the user changes anything, the list greys out. Clicking Start draft checks again.

### CUJ 4: Fill rows with Chaos and re-roll

*   **Given**: The default panel is showing.
*   **When**: The user picks "Fill rows with... Chaos: Core sets only" and then clicks "Re-roll all".
*   **Then**: The three rows show three different core sets, each marked as set by hand. After "Re-roll all" the rows show three sets drawn from the same shuffled bag, where every set appears once before any repeat.

### CUJ 5: A cube that sets its own pack count

*   **Given**: The default panel is showing.
*   **When**: The user sets row 1 to The Original Recipe Twobert, a cube whose file says `NumPacks: 5`, `NumPlayers: 4` and `Booster: 9 Any`.
*   **Then**: The panel has 5 rows of that cube and a pod of 4, and a note says the row count was set by the cube. The total line reads "5 packs, 9 cards each, picks 1 / 1 / 1 / 1 / 1, pod of 4". If the user then removes a row, the panel keeps 4 rows.

## Technical Plan (Architecture)

### Overview of the change

Four code layers change, and this section has six parts (the four layers, the fill actions and logging). Localization strings and tickets are covered in the Detailed Implementation Plan. The design keeps the new logic out of Swing so it can be tested without the GUI.

1.  **Edition data and loader** (`forge-core`, `forge-gui/res/editions`): booster templates get names, and a separate field on `CardEdition` returns the product to draft for existing callers.
2.  **A new model package in `forge-gui`** (`forge.gamemodes.limited.setup`, no UI imports): the rows, the cascade, the defaults, the validator, and the pack builder.
3.  **`BoosterDraft` and the pick rule** (`forge-core`, `forge-gui`): a `PickRule` type serves the new path, and `keepsPackAfterPick` becomes per round. The network event keeps `DoublePick`.
4.  **The desktop panel** (`forge-gui-desktop`): a new panel inside `VSubmenuDraft`, wired by `CSubmenuDraft`.

```text
 edition files ──► CardEdition (named templates + draftable-template field)
                        │
 cubes (.draft) ────────┤
                        ▼
 DraftSetup (rows, pod, cube stock)  ── resolve() ──►  ResolvedSetup (pure data)
        ▲  edits from panel                                   │ on Start
        │                                                     ▼
 DraftSetupPanel (Swing)                          PackPlanner (validate + build)
                                                    │               │
                                          problems list         PlannedDraft
                                                              (suppliers, PickRules,
                                                               pod, land set, rankings)
                                                                    │
                                                                    ▼
                                              BoosterDraft.createDraft(PlannedDraft)
                                                                    │
                                                           CEditorDraftingProcess
```

### 1. Edition data and loader

**Data.** Add a `BoosterType=<name>` line to the metadata block of 33 edition files in `forge-gui/res/editions`, directly after the `Booster=` line. A missing line means Draft.

The 33 files, by name: 21 `Play` (a 14-card booster with a `Wildcard` slot and no `Alchemy` slot, from Murders at Karlov Manor to Star Trek, including Through the Omenpaths, which is online but has no `Alchemy` slot), 10 `Digital` (the online Alchemy sets, each with an `Alchemy` slot, including Alchemy Murders at Karlov Manor, which has 14 cards), 1 `Mystery` (Mystery Booster Commander Edition, 20 cards from named sheets) and 1 `Playtest` (The Zeta Set, 7 cards). The file names are listed once, in Implementation Step 2.

**Loader** (`CardEdition.java`, around lines 641-656 and 862-900):

*   The `Booster=` line registers a template under the name from `BoosterType=` (default `Draft`). The explicit `DraftBooster=`, `CollectorBooster=` and `SetBooster=` keys keep registering under their own names, and `DraftBooster=` wins over an unnamed `Booster=`.
*   The template read from `Booster=` is still built as `SealedTemplateWithSlots` when `BoosterSlots=` exists, whatever its name, so the slot replacements are kept.
*   **Draftable template field** (author decision: "the booster to draft" is looked up separately from a product's type name). After a set's templates are read (after the loop at `CardEdition.java:875-882`) and before `res.hasBoosterTemplate()` runs at line 900, the loader sets a private field on `CardEdition` to the `Draft` template if one is registered, otherwise to the template read from `Booster=` (the existing `boosterTpl`, line 338, keeps holding that one). A set whose only products are `CollectorBooster=` or `SetBooster=` gets no draftable template, so the editions that count as draftable are exactly the ones that count today. `getBoosterTemplate()` with no argument and `hasBoosterTemplate()` read the field, so `CAN_MAKE_BOOSTER` stays true for sets whose only booster is named Play. An explicit `getBoosterTemplate("Draft")` still returns the Draft product only, so asking for a draft booster never returns a play booster by accident. `boosterTemplates` holds real products only, so `getAvailableBoosterTypes()`, `getRandomBoosterKind()` and every caller that walks them (`CardEdition.java:1085`, `BoosterPack.java:34`, `QuestWinLoseController.java:591`) are unchanged. For Star Trek the list is `Play`, so a shop pack reads "Star Trek Play" in place of "Star Trek Draft".
*   The global booster map in `CardEdition.Collection.getBoosterGenerator` registers the draftable template under the plain set code, and every real product under the set code plus its name (as it does for Collector and Set today; a product named `Draft` stays under the plain code only, with no `Draft` suffix, as today). The plain code therefore keeps resolving for `CardBlock`, `MetaSet`, `BoosterDraft.addBooster`, sealed, Quest, Adventure, `FatPack` and `BoosterBox`, which read it through `getBoosters().get(code)` (Open Questions lists them).
*   **Missing-label warning.** When a `Booster=` line has no `BoosterType=` and its template has a `Wildcard` slot and 14 cards (the play-booster shape), the loader logs a warning naming the edition. Custom editions may trip it, so it never fails a load. It only logs: the Implementation Step 2 test fails the build if a shipped edition trips it, so a new shipped set that trips the rule is caught at build time. None of the shipped editions that keep the default name matches (checked by script over the edition files that have a `Booster=` line and no `DraftBooster=` line: the other 14-card templates, Kaladesh Remastered and Amonkhet Remastered, have no `Wildcard` slot).

**Newest set.** Add `CardEdition.Collection.getNewestBoosterSet(Date today)`: iterate `getOrderedEditions()` (newest first) and return the first edition whose type is CORE or EXPANSION, whose date is not after `today`, and for which `hasBoosterTemplate()` is true. This mirrors `CardDb.java:609-623` with the date test reversed. The `Type=` text is read case-insensitively (`CardEdition.java:891`), so "Core" and "Expansion" match.

### 2. Model package `forge.gamemodes.limited.setup`

All classes here are plain Java with no Swing or libGDX. The cascade reads set data through one small interface, `SetCatalog`, so its tests run with a fake, without the card database or GUI. The planner reads real cards through the existing sheet code and is tested on real data (G13).

**Data types.**

*   `PackSource`: either `SetSource(code)` or `CubeSource(cubeName)`.
*   `BoosterChoice`: a booster type name (`Play`, `Draft`, `Digital`, ...), or `GENERIC`. For a cube row it is always the cube's own layout and is not editable.
*   `PickRule` (in `forge-core`, `forge.card`): two integers, picks on the first pass and picks on every later pass, both 1 to 4. `PickRule.of(n)` is (n, n) for n from 1 to 4 and throws `IllegalArgumentException` otherwise; `PickRule.FIRST_PICK` is (2, 1). There is no public constructor, so no other pair exists. `picksForPass(passIndex)` is zero-based: pass 0 is the pack the seat opened itself in the round (see Background and Terminology). `maxPerPass()` is the larger of the two numbers. `fromLegacy(DoublePick, podSize)` converts the file vocabulary (file values `Never`, `Always`, `WhenPodSizeIs4`, `FirstPick`; code names `NEVER`, `ALWAYS`, `WHEN_POD_SIZE_IS_4`, `FIRST_PICK`): `NEVER` is `of(1)`, `ALWAYS` is `of(2)`, `WHEN_POD_SIZE_IS_4` is `of(2)` at pod 4 and `of(1)` otherwise, `FIRST_PICK` is `FIRST_PICK`. `equals` and `hashCode` compare the two numbers. The new path uses it; the network event keeps `DoublePick` (G12).
*   `Field<T>`: a value plus a `manual` flag, used for a row's source and booster type.
*   `PackRow`: `Field<PackSource> source`, `Field<BoosterChoice> booster`, and a `PickRule picks` that is null while the row uses its set default.

**`DraftSetup`** (mutable, one per open panel):

*   State: the list of rows, the pod size as an `Integer` (null while it follows the default), a map from cube name to stock mode (`EACH_CARD_ONCE` or `EVERY_LISTED_COPY`; a cube enters the map with the mode its file's `Singleton` flag gives, and the entry is deleted with the last row that uses the cube), the current fill (Chaos theme, block, import, or none), and the Chaos bag.
*   Operations: `addRow()` (a new row has no manual fields; refused at 12 rows), `removeRow(i)` (not allowed for row 1 or when one row is left, so the cascade always has a root), `setSource(i, source)`, `setBooster(i, choice)`, `setPicks(i, rule)`, `followAbove(i, field)` (source or booster), `usePicksDefault(i)`, `setPod(n)`, `usePodDefault()`, `setCubeStock(cube, mode)`, `fillChaos(theme)`, `rerollAll()`, `fillBlock(block)`, `fillImport(cube)`.
*   Defaults: `DraftSetup.createDefault(today)` builds 3 rows from `getNewestBoosterSet(today)` with booster type Play.
*   Cube pack count: when a cube becomes the source of row 1 (`setSource` on row 1, or `fillImport`), `DraftSetup` sets the row count to the cube's `NumPacks` (the old custom path reads it at `BoosterDraft.java:575`). New rows copy the row above, rows are removed from the end, and the result carries a note naming any removed row that had a hand-set field. It is applied once, at that moment; later `addRow` and `removeRow` calls are never overridden, and choosing a different cube on row 1 applies its `NumPacks` again. Choosing a cube on any other row changes no row count.

**`resolve()`** is a pure function returning an immutable `ResolvedSetup`. For each row it gives: the effective source and whether it is inherited or manual; the effective booster (type name, card count, a note when it fell back); the effective pick rule and whether it is manual or the set default; and cube stock mode for cube rows. It also gives the pod size and whether it is hand-set, a one-line note when a default pod size or pick default changed because of an edit, the data for the total line, and the land set and rankings file. The rules:

*   Row 1 uses its own source and booster type. A later row uses its own value if that field is manual, otherwise the effective value of the row above.
*   Booster type fallback: if the set lacks the wanted type, use Play, then Draft, then the first other type, then the generic layout, and record the note. A set without booster data uses the generic layout. A cube row always uses the cube's layout. A row below it that follows the row above takes the wanted booster type of the nearest row above that is not a cube, or Play when every row above is a cube. A cube row never changes the wanted type, so a type survives a cube row. Example: rows Set(Play), Cube, Set(follows) resolve to Play, the cube's layout, Play. Switching a row from set to cube and back restores the wanted type, because `resolve()` recomputes it from the fields each time.
*   Pick rule: the manual value if the row has one, otherwise the row's own set default for the current pod size, `PickRule.of(1)` for a cube. The set default comes from `DraftOptions.getPickRule(podSize)`. The pick rule never reads another row.
*   Pod size: the manual value, otherwise the first row's recommended size (a cube uses its `NumPlayers`, otherwise 8), clamped to 2 to 8.
*   Land set and rankings file (the new path carries both, as `createDraft` does today): the land set is the first row's set when the set has basic land cards in its data, otherwise a random set that has all basic lands (the rule the old Full path uses, `BoosterDraft.java:124`); for a cube first row it is the cube file's land set (the old custom path, `BoosterDraft.java:579`). The rankings file is the first cube row's custom rankings file, otherwise none. Later rows never change either value. The land-set rule above was read in `BoosterDraft.java` and not run.

**`PackPlanner`** validates and builds when the user confirms.

*   Inputs: a `ResolvedSetup`, and one `long` seed generated at each Start (used to create one `Random`, which the planner passes to every draw: the set packs, the cube draw and the Chaos fill; the seed is logged, so a bug report can reproduce the draw).
*   Output: a `PlanResult`, either a `PlannedDraft` or a list of `Problem` records (rows, slot, needed, available, suggested fixes), plus any warnings. It reports all problems in one pass.
*   **Per-slot check for every source.** Before drawing, for every slot of every row, the number of distinct eligible cards (counted through the existing sheet builder, `BoosterGenerator.makeSheet`, so rarity weighting and the foil `+` conversion are not re-implemented) must be at least the slot's count per pack. Otherwise the slot is a problem. This is what stops `PrintSheet.random` from padding a short sheet with duplicates (`PrintSheet.java:138-145`).
*   **Sets and cubes in "every listed copy" mode:** after the check, packs are drawn with the existing `BoosterGenerator` / `UnOpenedProduct` path for sets, passing the seeded `Random` through the overloads added in Implementation Step 1, and by drawing with replacement for infinite cubes.
*   **Stock cubes:** all rows that use the same cube share one pool. A card is one entry of the cube's file (a name with its printing, counted with its listed quantity), the way the existing stock mode counts it (`UnOpenedProduct` removes a drawn card from its sheet as that printing), so two printings of one name are two cards. The exactness claims below hold under this definition. The planner counts demand as rows x seats x cards per pack, per slot, and reports a problem for each slot whose demand exceeds its distinct eligible cards, and for the cube as a whole when the total exceeds the pool. It then draws every pack from the shared pool without replacement, filling the slot with the fewest eligible cards first, in a shuffled order within a slot. A card used in one pack is gone for every other pack, across slots and rows. If a draw still finds a slot empty, the result is a problem with the slot and the counts, never a padded pack. With one `N Any` layout (95 of the 96 shipped cube files) this is exact. With the rarity layout of the 96th, the slots cannot overlap, so it is exact there too. Where slots overlap (filtered slots, ticket 10), it can report a failure that a full matching would avoid. Exact matching moves to ticket 10, and the `Problem` record shape does not change. A problem entry gives the rows, the slot, the demand, the number of distinct eligible cards, and fixes: fewer packs, a smaller pod, or "every listed copy". Slot counts come from the cube's `Booster:` line.
*   **Pack-size warning** (not a block): for each row, the picks taken from one pack in one full lap around the pod, which are `later * pod + (first - later)` (for pick-n that is `n * pod`, for `FIRST_PICK` it is `pod + 1`), should not exceed the pack's card count. If they do, the row gets a warning (fixes: fewer picks, smaller pod). The engine moves on when a pack runs out (by reading `BoosterDraft`, not run): a round ends when all its packs are empty, and a seat that receives an empty pack passes it on. So Start becomes "Start anyway" and a second click starts the draft.
*   **Result:** `PlannedDraft` holds the pod size, one `IUnOpenedProduct` per round (see `PrebuiltRound` below), one `PickRule` per round, the land set code, the rankings file name, a product name, the seed, and a log record of the resolved config.

**`PrebuiltRound`** (decision: wrap packs as generators) implements `IUnOpenedProduct` and holds the already-built packs for one round (one list of cards per seat). Each `get()` returns the next pack. A call after the last pack throws `IllegalStateException`, and the contract is exactly `pod` calls to `get()` per round. It also exposes `peekPacks()` so the log and tests can read the plan without calling `get()`.

### 3. `BoosterDraft`, `DraftPack`, `LimitedPlayer` and the pick rule

*   **`PickRule` serves the new path, and `DoublePick` stays for the old one.** `DraftOptions` (`forge-core`) keeps parsing `DoublePick=` text into the enum and adds `getPickRule(int podSize)`. The old path, the network lobby and `NetworkEvent` keep using `DoublePick` and are unchanged.
*   **Per-round rule.** `BoosterDraft` holds one rule source per round, a function from pod size to `PickRule`. The new path installs constants (`setPickRules(List<PickRule>)`). The old factories, `setDoublePick` and `choosePicks` install the legacy converter for the stored `DoublePick`, so the rule is read with the pod size at that moment, because `setPodSize` and the network path can change the pod size after the factory returns. `getDoublePick()` still returns the stored legacy value.
*   **`keepsPackAfterPick(pack)`** uses counters kept on the pack, not parity. `DraftPack` counts the picks taken from it in its current pass and the passes it has been through. The method returns true while the picks in this pass are fewer than `rule.picksForPass(pass)` and the pack still has cards. Per-pack counters give the same answer offline and on the network host, because the pack carries them from seat to seat. Reason: the old test `draftedThisRound % 2 == 1` goes wrong if a pack runs out mid-pass, because the next pack then starts at the wrong parity. `draftedThisRound` stays for the Conspiracy effects and the AI. The exact counter updates are in Implementation Step 4.
*   **New factory** `BoosterDraft.createDraft(PlannedDraft)`: builds a draft with the plan's pod size, `product` set to the plan's `PrebuiltRound` list, the plan's pick rules, the land set and rankings file set only after the plan succeeded, then `initializeBoosters()`. The new path calls the protected constructor `BoosterDraft(LimitedPoolType, int numPlayers)` with `LimitedPoolType.Full` and the plan's pod size, which builds the `LimitedPlayer` list for the pod. It never calls `generateProduct`, so `Full` is only a placeholder.
*   **Old factories** (`createDraft(LimitedPoolType)`, the 4-argument `createDraft`, `createDraftForNetwork`) keep their code and signatures and are not rewired to the new builder. They run on the changed pick loop (see G12).
*   `BoosterDraftHost` is unchanged: it already calls `keepsPackAfterPick` and reads the pick number from per-seat counts.

### 4. Fill actions

*   **Chaos:** the theme list and the edition filter come from `FModel.getThemedChaosDrafts()` and `ThemedChaosDraft.getEditionFilter()` (the code at `BoosterDraft.java:234-262`). The bag is the existing `BagRandomizer` (`forge-core/src/main/java/forge/util/BagRandomizer.java`), which already returns every item once before reshuffling; Implementation Step 1 gives it a constructor that takes a `Random`, so tests can seed it. `fillChaos` builds its own `BagRandomizer` over the theme's editions with the planner's seeded `Random` (it does not share the bag inside `ChaosBoosterSupplier`, a private field with no accessor) and draws one edition per row. `rerollAll` redraws every row from the same bag. Filled rows are marked manual.
*   **Block:** `fillBlock(block)` reads the block's sets and booster count (`CardBlock.getCntBoostersDraft()`) and writes one row per pack. A block of one set with a pack count of 3 writes 3 rows. Filled rows are marked manual.
*   **Import:** `fillImport(cube)` uses the existing `CubeImporter` (`BoosterDraft.java:279-300`) and writes a cube row.

### 5. Desktop panel

*   `VSubmenuDraft` (`forge-gui-desktop/.../sanctioned/VSubmenuDraft.java`): remove the "New Booster Draft Game" button and add the new panel above the deck list. The existing Start button keeps its function and gets the caption "Start match" (`StartButton` gains a `setCaption` method; see Implementation Step 6).
*   New classes `VDraftSetupPanel` (view: pod size selector, the row table, the cubes strip, fill menu, "Show all sets", total line, problem list, "Start draft") and `CDraftSetupPanel` (controller: holds the `DraftSetup`, converts events into model calls, runs the planner, starts the draft). Files and line numbers are in Implementation Step 6.
*   The row table has a maximum height of about four rows and scrolls inside it. Add row is disabled at 12 rows. The panel is rebuilt from `ResolvedSetup` after every edit. Row 1 has no remove control.
*   While the user edits, the total line also shows an advisory estimate for each stock cube ("needs 480 cards, cube has 360"). It is arithmetic on the resolved setup, not a build, and it never blocks. Nothing is built or validated until Start.
*   Problems from the planner appear in the panel, grouped by row, and grey out after the next edit. Warnings (the pack-size case) appear the same way, and Start becomes "Start anyway".
*   On Start draft, `CDraftSetupPanel` runs `PackPlanner` off the Swing thread, then on success calls `BoosterDraft.createDraft(PlannedDraft)` and starts `CEditorDraftingProcess` the way `CSubmenuDraft.setupDraft` does today (`CSubmenuDraft.java:154-171`), minus `DraftPicksSelector`.
*   **Start states.** The panel is in one of five states: idle, building, problems, warnings, started. Start draft moves idle to building: the Start button and every edit control are disabled and a busy indicator shows, so a second click is ignored and an edit cannot change the setup that is being built. When the planner returns, the panel shows problems (Start enabled again; the list greys out at the next edit), warnings ("Start anyway", one more click), or starts the draft. There is no Cancel button in the first release, because the build is bounded; if the user leaves the submenu while building, the result is dropped.
*   Symbols for state: an arrow for "follows the row above", a pencil for "set by hand", a lock for read-only. Colour is secondary. The pod size and the pick count use the same pencil when set by hand.
*   The set picker lists sets for which `hasBoosterTemplate()` is true, newest first. "Show all sets" adds the rest, labeled generic.

### 6. Logging

At draft start, log one line per round: source, booster type name and whether it fell back, pick rule, manual flags, cube stock use, and the planner seed.

### Out of this plan

The custom booster editor, presets, the slot filter language and exact matching (ticket 10), the mobile screen (ticket 13), and the network, Quest, Adventure and sealed entry points, including the network pick tag and view (ticket 14). Logging of network drafts started from the new path also belongs to ticket 14.

## Alternatives Considered

Each entry gives the option, why it was not chosen, and who decided. "Rejected by author" means the author chose a different option after the trade-offs were laid out. Items marked "Deferred" were not rejected: they belong to a later ticket and the first release does not need them.

### Product and setup screen

*   **Keep the pool-type chooser (Full, Block, Chaos and so on) as the way to pick packs.**
    *   Rejected by author: picking "Full vs Block vs Fantasy" is the wrong question. The author wants to choose a number of boosters, a booster type, and the set or cube each comes from. Chaos and Block remain as fill actions that write real rows (G11), so they stay available.
*   **Chosen, option C: the rows live inside the Draft submenu (G1).** Options A and B follow.
*   **Option A: the existing "New Booster Draft Game" button opens a new setup screen.**
    *   Rejected by author: the author chose to put the rows inside the Draft submenu (option C). Option A keeps the old button and adds a second screen to maintain.
*   **Option B: the same button, with a preference that switches between the old chooser and the new screen.**
    *   Rejected by author: the author chose option C. Option B keeps both flows alive and hides the new one behind a setting that most users would not find.
*   **Submenu layout: let the panel grow and shrink the deck list.**
    *   Rejected by author: with many rows it can squeeze the deck list to nothing or push the Start match button off screen on a small window. The author chose a table that scrolls inside the panel.
*   **Submenu layout: move the finished-deck list into a collapsible section that collapses at more than 3 rows.**
    *   Rejected by author: it adds an extra click to start a match, and the collapsed state depends on the row count, which can surprise users.
*   **Remove Chaos and Block outright.**
    *   Rejected by author: removing them is a visible loss for people who use them. They become "Fill rows with..." actions.
*   **Allow several sources inside one row (a mixed pack).**
    *   Rejected by author: one source per row (the author's own description of the model). Mixed packs come from different rows. The brief's reviewer objections (section 2.2) made the same point.
*   **Validate on every edit.**
    *   Rejected by author: building all packs after each edit costs time on large cubes, and the draws are random, so the problem list would change between edits. The author asked for the check to run once, when the user confirms.
*   **A quiet background check (the brief's section 2.3, item 2):** the planner runs while the user edits, and errors show only after the first blocked click on Start, then stay live.
    *   Rejected by author: it keeps the same cost and the changing results as validating on every edit, and needs a planner that is fast and cancellable. One check at confirm is simpler and gives the user one list.

### Cascade and pick counts

*   **No cascade: "add row copies the row above" plus an "apply to all rows" control.**
    *   Rejected by author: it has no hidden state and costs less, but changing the set on all rows takes one edit per row, which defeats the one-edit behavior the author described (changing the first row's set changes the second and third, until a row is set by hand).
*   **A cascade per row (editing any field detaches the whole row).**
    *   Rejected by author: changing only the booster type on row 3 would stop row 3 from following the set on row 1.
*   **A pick count that inherits from the nearest hand-set row above.**
    *   Rejected by author: a count that follows the nearest hand-set row hides which row a number comes from. The chosen rule (a set's own default, or a hand-set value) costs one edit per row when the author wants pick-2 everywhere. An "apply to all rows" control can be added later.
*   **Drop `FirstPick` (Double Masters, Double Masters 2022 default to pick-1).**
    *   Rejected by author: it would change how two sets draft without saying so.
*   **A pick pattern such as `2,1` for every pack.**
    *   Rejected by author: it covers `FirstPick` and more, but it adds a pattern field to the UI and to the pack-size check for two sets. `FirstPick` stays as one extra pick value.
*   **A pick count field owned by each mode rather than the shared row.**
    *   Rejected in the brief (section 2.2, structural objection): the shared row holds pack content only. The author then decided that the pick count is per pack, so it lives in the row.

### Booster types and edition data

*   **Cubes with a chosen booster type per row.**
    *   Rejected by author: a cube row has one booster type, the cube's own layout from its `.draft` file, shown read-only.
*   **Stock or infinite as a field on each row.**
    *   Rejected by author: it would let two rows disagree about the same cube and make stock accounting harder. It is one setting per cube.
*   **Leave every booster named "Draft" and have the user tell them apart by the set.**
    *   Rejected by author: play boosters, draft boosters, digital Alchemy boosters and the others are different products with different contents. They get their own names (`Play`, `Digital`, `Mystery`, `Playtest`).
*   **Make an explicit `getBoosterTemplate("Draft")` fall back to the Play template for sets with no Draft product (the brief's wording).**
    *   Rejected by author: asking for a Draft booster would return a Play booster, so the name no longer says what you get. The author asked for a separate lookup for "the booster to draft". The author first chose a reserved `TournamentDraft` key in the template map, then replaced it with a separate field: every list of product names would have to skip the key, and a future caller that walks the map would show it twice.
*   **A `BoosterPurpose` enum with `getBoosterFor(purpose)` and a map of real products only.**
    *   Rejected by author: it keeps aliases out of the map but needs callers to migrate to a new method, and two ways to ask coexist until they do. The separate field keeps the map clean and adds no caller-facing method.
*   **Derive the product from the slot shape (14 cards with a `Wildcard` slot is Play) instead of tagging 33 files.**
    *   Rejected: the shape already needs exceptions. Alchemy Murders at Karlov Manor has 14 cards but is Digital, Through the Omenpaths is online but Play, and Commander Masters and Mystery Booster Commander Edition both have 20 cards. A rule would hide those choices in code instead of data. The shape is used only for the loader warning.
*   **Rename `Booster=` to `PlayBooster=` in the Play files (the brief's section 5.4, item 1).**
    *   Rejected: it is more explicit but breaks every reader of `Booster=`, including custom editions, until a loader alias exists. `BoosterType=` adds one line and leaves `Booster=` valid.
*   **A metadata line that marks which product is the draft booster.**
    *   Rejected by author: it needs 22 more data lines or a rule that makes them redundant, and the flag can disagree with the rule.

### Pack building and validation

*   **Exact matching of cards to slots (augmenting paths) for stock cubes.**
    *   Deferred to ticket 10 (see Deferred to later tickets). Greedy fill alone can give order-dependent false failures when slots overlap, so the first release fills the scarcest slot first, which is exact when slots do not overlap and can reject a valid setup when they do.
*   **Per-slot counts only, with overlapping slots an error in stock mode.**
    *   Rejected by author: it would block cubes with overlapping slots until ticket 10 adds filtered slots anyway.
*   **Keep the existing `PrintSheet.random` behavior (pad a short sheet with duplicates) for the new builder.**
    *   Rejected: it hides a configuration error as a duplicated card. The new builder reports it.
*   **Build packs lazily, one at a time.**
    *   Rejected by author: boosters share a stock, so the packs are built up front at confirm. This also makes confirm the validation point.

### Code structure

*   **A `DraftPlan` object with a `BoosterDraft.fromPlan` factory.**
    *   Rejected by author: it leaves two ways to initialize packs inside `BoosterDraft` until the old paths move over, and `initializeBoosters` changes. The plan is wrapped as pack generators (`PrebuiltRound`) instead. The cost is that the built plan is hidden inside the generators, so `PrebuiltRound` exposes `peekPacks()` for logs and tests.
*   **A subclass `PlannedBoosterDraft` of `BoosterDraft`.**
    *   Rejected by author: it needs the private `players` and `nextId` fields opened and leaves two pick-rule implementations.
*   **A recipe (rows plus a seed) that a pure function turns into packs.**
    *   Not chosen for the first release. The recipe model would make a draft reproducible and sendable to a network host. The planner and `PlannedDraft` already hold the resolved setup, so this can be added with the network work (ticket 14) without redoing the model.
*   **Replace `DoublePick` in the engine, the lobby dialog and every caller at once.**
    *   Rejected after review: it changes more files and types than the first release needs. `DoublePick` stays for the old path and the network, and the engine converts it to a `PickRule` when it reads it.
*   **Remove the old factories (`BoosterDraft.createDraft*`).**
    *   Rejected: Quest, Adventure, sealed and the network lobby still call them. They stay as they are (G12).

### Deferred to later tickets

*   **How slot filters are written** (extend the existing slot string language, a structured schema, or reuse of `AdvancedSearch`): the author said strings are fine, with `mv`, type and a Scryfall-style subset applied to the selected pool later. Deferred to ticket 10.
*   **Where custom booster presets are stored** (the `.draft` format or a separate versioned directory): deferred to ticket 10.
*   **A custom booster editor with slot counts and filters per slot:** deferred to ticket 10. The first release ships rows, cascade and defaults first.
*   **Exact matching of cards to slots for stock cubes.** The author chose it during drafting. Review found that overlapping slots only arise from filtered slots, which arrive in ticket 10: 95 of the 96 shipped cube files use one `N Any` layout and the 96th splits by rarity, so no shipped cube has overlapping slots. Deferred to ticket 10 on that evidence. The first release draws without replacement from one shared pool, scarcest slot first, and keeps the `Problem` record shape so matching can replace the draw later.
*   **Moving the network event pick tag and view to `PickRule`.** The author chose it during drafting. Review found that it brings a wire-format change into a release that defers the network flow. Deferred to ticket 14. The engine converts the stored `DoublePick` when it reads it, so network drafts keep working.
*   **Re-rolling one Chaos row.** Deferred: re-roll all is enough for the first release, and the single-row rule needs its own edge cases (bag refill, a theme with as many sets as rows).

## Non-Functional Requirements

*   **Performance.** Building all packs at confirm must not freeze the window, so `PackPlanner` runs off the Swing thread and the panel shows a busy state. Sets use the existing generator, so their build time should match a draft start today; Implementation Step 0 records the baseline. A stock cube is one draw without replacement from a shared pool: 4 packs for 8 seats of 15 cards is 480 cards drawn from a cube of up to about 800 cards (`The Peasant's Toolbox` lists 796). Rows are capped at 12, so the worst case is 12 packs x 8 seats x 15 cards for a set, and 6 packs for the largest cube. Implementation Step 0 records the time for a 4-pack, 8-seat draft of `Cube Tutor 720` and for a 12-row, 8-seat draft of one set as the baselines, and the same cases after the change must be no slower. The planner only reads shared card data and builds packs through the code the draft start uses today. The planner runs on one single-thread background executor owned by `CDraftSetupPanel`, with edits disabled while it runs, and its result returns to the Swing thread. `BoosterGenerator.getPrintSheet` is already `synchronized` (`BoosterGenerator.java:60`).
*   **Compatibility.** Network events, saved deck tags (`eventPicks:NEVER`, `ALWAYS`, `FIRST_PICK`) and `NetworkEventView` are unchanged. Quest saves store boosters by set code, which keeps resolving through the plain set code. The old factories keep their signatures. They see three changes: the pick loop (`keepsPackAfterPick` counts picks per pass instead of testing parity, for every draft including network hosts), the renamed templates (shop packs read "Star Trek Play"), and the draftable-template lookup. The golden test (Implementation Step 0) and the old-factory regression (Implementation Step 4) cover them.
*   **Visible naming changes.** Pack names for the 21 play-booster sets change from "<set> Draft" to "<set> Play" in the Quest and Adventure shops. Mystery, Digital (the 10 Alchemy sets) and Playtest packs show their new names too. This is intended (G6) and listed in the release notes.
*   **Accessibility.** State is shown by symbol and text (follow, hand-set, read-only, generic), not by colour alone. Every control must be reachable and operable from the keyboard; the manual check in the Verification Plan walks the whole panel with Tab and Enter. Error text names the row and the slot.
*   **Logging.** The resolved configuration and the seed are logged at draft start (see Technical Plan, section 6). A planner problem is never swallowed: it is shown in the panel and written to the log.
*   **Rollout and rollback.** See "Landing as stacked commits, and rollback" at the end of the Detailed Implementation Plan. There is no feature flag: the old chooser is removed from the UI in Implementation Step 6, and Implementation Steps 1 to 5 leave the old submenu working.
*   **Security and privacy.** No new file or network code. The panel reaches the existing `CubeImporter` (a CubeCobra URL fetch) through the Import fill, with the same behaviour as today.

## Risks and Mitigations

| Risk | Trigger | Impact | Mitigation | Step | Owner and state |
| --- | --- | --- | --- | --- | --- |
| The pick-loop rewrite changes drafts that work today | Any draft after Implementation Step 4, including Quest, Adventure, sealed and network hosts | Wrong pick counts or a stuck draft | `BoosterDraftGoldenTest` and the old-factory regression (pick-1, pick-2, Double Masters at `FIRST_PICK`); Implementation Step 4 stays alone in its commit | Implementation Step 4 | Decided before Step 4 merges |
| An Adventure save stores a booster by template name | An unopened pack in an Adventure player save | The saved pack stops resolving | Read the Adventure save code before Implementation Step 2a merges; if a name is stored, add a migration to this design first (Open Questions) | Implementation Step 2a | Merge gate: decided before Step 2a merges |
| A slot name fails in the real generator | One of the 33 relabelled files uses a slot the generator rejects | That file's packs fail to build | `BoosterTypeTest` builds a pack per file; fallback is to leave that file without `BoosterType=` (Open Questions) | Implementation Step 2a | Merge gate: decided before Step 2a merges |
| The per-slot check blocks a set that drafts today | A set with a short sheet or a small slot | Start is blocked for that set | `PackPlannerTest` runs the check over every edition with a draftable template (decision: Start stays blocked for sets); a failure blocks the merge until that set's data is fixed or the policy is revisited | Implementation Step 3 | Merge gate: decided before Step 3 merges |
| The planner runs off the Swing thread | The build reads shared card data while the panel idles | A race, or a frozen panel on a large build | One background worker, rows capped at 12, edits disabled while building, baselines of the worst cases in Implementation Step 0 | Implementation Step 6 | Decided: one worker |
| A cube's `NumPacks` removes rows the user set by hand | The user picks a different cube for row 1 after editing rows | Hand-set rows are removed | A one-line note names the change and any hand-set row removed | Implementation Step 3 | Author, accepted |

## Additional Resources

*   `concepts_brief.md`: the brainstorm brief, written before this design (see Background and Terminology for how it and the tickets are used). The brief is not committed to the repository yet, so another branch cannot follow this link until it is.
*   Commands behind the counts in this document: `grep -h '^Booster' forge-gui/res/draft/*.draft | sed -E 's/[0-9]+/N/g' | sort | uniq -c` (cube layouts: 95 `N Any`, one rarity layout); `grep -l '^NumPacks' forge-gui/res/draft/*.draft | wc -l` (96); a one-off script that sums the slot counts of each `Booster=` line in `forge-gui/res/editions` (the 14-card and `Wildcard` figures).
*   `egm-tickets/01-draft-setup-flow.md` and tickets 10 to 14: the work this design defers.
*   Code read for this design: `BoosterDraft.java`, `LimitedPlayer.java`, `CustomLimited.java`, `UnOpenedProduct.java`, `PrintSheet.java`, `BoosterGenerator.java`, `CardEdition.java`, `DraftOptions.java`, `BagRandomizer.java`, `NetworkEvent.java`, and the edition and cube files named in the plan.

## Future Improvements

*   **Custom booster types, presets and the slot filter language.** Ticket 10.
*   **Exact matching of cards to slots for stock cubes**, once filtered slots can overlap. Ticket 10 (details in Alternatives Considered).
*   **Pick patterns and AI at pick-3 and above.** Patterns such as `3,1`, and checking how well the AI drafts when it takes three or more cards from a pack. Ticket 11.
*   **Pod size with mixed rows and the max pod size.** Per-set maximum pod sizes (`MaxPodSize` is parsed but no file sets it). Ticket 12.
*   **Mobile setup screen.** Ticket 13.
*   **Network, Quest, Adventure and sealed entry points** using the panel's builder, including sending the resolved plan to a network host, and moving the network event pick tag and view from `DoublePick` to `PickRule` (per-round tag list, `NetworkEventView.serialVersionUID`, `DraftPicksSelector`, `CLobby`). Ticket 14.
*   **Re-roll of a single Chaos row**, if re-roll all proves too coarse.
*   **An "apply to all rows" control** for pick counts, if one edit per row proves tedious.
*   **A recipe form of the setup** (rows plus a seed) so a draft can be reproduced and shared. The first release already logs the seed of each Start.
*   **A short user guide** for the panel (`docs/Draft-Setup.md`) once the first release ships.

--------------------------------------------------------------------------------

## Detailed Implementation Plan

Paths are from the repository root. "New" files do not exist yet. The order below is the build order, and each step is one stacked commit (Step 2 is two commits, 2a and 2b): each compiles and passes the existing tests before the next one starts (see "Landing as stacked commits, and rollback" at the end). The old Draft submenu keeps working until Step 6.

### Step 0: Baseline before any change

*   **New** `forge-gui-desktop/src/test/java/forge/gamemodes/limited/BoosterDraftGoldenTest.java` (TestNG, in package `forge.gamemodes.limited` so that it can reach the protected constructor and the `product` list; `@BeforeClass` calls `TestUtils.ensureFModelInitialized()`). The old factories are called through dialogs, so the test builds the draft the way the static factory does, without the chooser: `new BoosterDraft(LimitedPoolType.Block, 8)`, three `new UnOpenedProduct(FModel.getMagicDb().getBoosters().get(code))` added to `product`, `doublePickDuringDraft` set from the edition's `DraftOptions`, then `initializeBoosters()`. It does this for Star Trek (which today has `Booster=` and no `DraftBooster=`) and for Double Masters (`DoublePick=FirstPick`). For each it records the card count and the rarity counts of one pack from each product (read from the `IUnOpenedProduct`), and the size of the pack offered at each of the first 8 picks of round 1 (taken by choosing the first card of `nextChoice()` through `setChoice(card, DeckSection.Sideboard)`); a pick-2 draft offers the same pack twice in a row, so the sequence shows the keep pattern. The expected values are stored in the test. Timings are not stored in the test: the pull request description lists, measured on the unchanged code, the boot time of `TestUtils.ensureFModelInitialized()`, the time from `initializeBoosters()` to the first `nextChoice()` of the 3-product, 8-seat draft above, and of a 12-product, 8-seat set draft built the same way (the cap's worst case for sets). "No slower" later means within 20 percent of the recorded value. The `Cube Tutor 720` cases cannot be built on the old code without a chooser dialog, so their timings are taken once, after Step 3, and are the baseline for Steps 4 to 6. Why: the old factories must keep producing the same pack shapes and the same keep sequence, and the baseline can only be taken before the change.
*   **New** `forge-gui-desktop/src/test/resources/forge/card/draftable-editions.txt` (the `resources` directory is new): the codes of all editions for which `hasBoosterTemplate()` is true before the change, one per line, sorted. It is written once by a `@Test(enabled = false)` method `writeDraftableEditions` in `BoosterDraftGoldenTest`, run by hand on the unchanged code, and the file is committed with Step 0. Why: `BoosterTypeTest` (Step 2) checks that none of them lost its template, without hard-coding a count that changes with every new set.

### Step 1: `PickRule`, the pick conversion, a seedable bag and seedable booster generation (forge-core)

*   **New** `forge-core/src/main/java/forge/card/PickRule.java`. A small immutable value type holding the picks on the first pass and on every later pass. Its methods and their meaning are listed under `PickRule` in the Technical Plan, section 2. Why: the enum cannot hold "3 cards every pass". It lives in forge-core because `DraftOptions` is there.
*   **Modify** `forge-core/src/main/java/forge/card/DraftOptions.java`. Keep the `DoublePick` enum and its parser as the vocabulary of the edition files, and add `getPickRule(int podSize)`, which converts through `PickRule.fromLegacy`. Why: edition files keep saying `DoublePick=Always`, and the engine needs a `PickRule`.
*   **Modify** `forge-core/src/main/java/forge/util/BagRandomizer.java`: change the field `private static Random random = new SecureRandom()` into a `private static final Random SHARED = new SecureRandom()` and an instance field `private final Random random`. The two existing constructors, `BagRandomizer(T[] items)` and `BagRandomizer(Iterable<T> items)`, set the instance field to `SHARED`, so `ChaosBoosterSupplier` behaves as before. Add `BagRandomizer(T[] items, Random random)` and `BagRandomizer(Iterable<T> items, Random random)`. `shuffleBag` reads the instance field. Why: the Chaos fill needs a bag a test can seed.
*   **Modify** the pack generation code so that a caller can pass the `Random`: `forge-core/src/main/java/forge/item/generation/BoosterGenerator.java`, `forge-core/src/main/java/forge/item/generation/UnOpenedProduct.java`, `forge-core/src/main/java/forge/item/BoosterSlot.java`, `forge-core/src/main/java/forge/card/PrintSheet.java` and `forge-core/src/main/java/forge/util/Aggregates.java`. Every place that reads `MyRandom.getRandom()` or calls `Aggregates.random`, `Collections.shuffle` or `PrintSheet.random` on the pack path gets a `Random` parameter: the eight `MyRandom` sites in `BoosterGenerator` (shuffle, foil chance, the 1-in-10 and 53/130/30 rolls, the common replacement), the `Aggregates.random` calls on that path, the `PrintSheet.random` calls, `BoosterSlot`'s weighted roll, and `UnOpenedProduct`'s draw. Public entry points: `BoosterGenerator.getBoosterPack(SealedTemplate, Random)` and `getBoosterPack(SealedTemplateWithSlots, Random)`, `UnOpenedProduct.get(Random)`, `PrintSheet.random(int, boolean, Random)` and `Aggregates.random(...)` overloads taking a `Random`. Each existing signature calls the new one with `MyRandom.getRandom()`, so no caller changes and the unseeded behavior is the same. As built, `BoosterGenerator` keeps the `Random` in a private `ThreadLocal` for the length of one pack (the same pattern as its `EXCLUDED_NAMES`) instead of adding a parameter to every private method; `BoosterSlot.replaceSlot`, `PrintSheet.random` and `Aggregates.random` take it directly. Why: a seed can only make set packs reproducible if every draw on the path uses the seeded `Random`. `PackPlannerTest` proves that for every edition with a draftable template (two builds with one seed are equal), which is how a missed call site shows up.
*   **New** `forge-gui/src/test/java/forge/card/PickRuleShould.java` (TestNG: `org.testng.annotations.Test`): `of(1)` to `of(4)` and `FIRST_PICK`; `of(0)` and `of(5)` throw `IllegalArgumentException`; zero-based `picksForPass`; `maxPerPass`; `fromLegacy` for `NEVER`, `ALWAYS`, `FIRST_PICK` and `WHEN_POD_SIZE_IS_4` at pods 4 and 8; `equals`. **New** `forge-gui/src/test/java/forge/util/BagRandomizerShould.java`: the same seed gives the same order, and every item appears once before any repeats. Why: forge-core has no test directory, and surefire in forge-gui runs only `**/*Should.java` (`forge-gui/pom.xml`), so every new forge-gui test is named `*Should`.

### Step 2: Named booster templates (forge-core and edition data)

*   **Modify** `forge-core/src/main/java/forge/card/CardEdition.java`, as specified in the Technical Plan, section 1: read `BoosterType` (around lines 862-882) and register the `Booster=` template under that name; add the draftable-template field after line 882 and before `res.hasBoosterTemplate()` at line 900, and make `getBoosterTemplate()` (no argument) and `hasBoosterTemplate()` (lines 641-657) read it; register the draftable template under the plain set code and every real product under code plus name in `Collection.getBoosterGenerator` (lines 1079-1093); add `Collection.getNewestBoosterSet(Date today)`, which returns null when no edition qualifies; log the missing-label warning. The loader rules: a `BoosterType=` value of `Draft`, `Collector` or `Set` is ignored with a warning (those names belong to the existing `DraftBooster=`, `CollectorBooster=` and `SetBooster=` keys); the per-edition map compares names exactly as written, while the registry is case-insensitive (`TreeMap`), so `Play` and `play` would share a registry key and the test of the 33 files uses the spelling in the file; warnings go to `System.err`, as the other loader messages do (`CardEdition.java:782`, `894`). `getAvailableBoosterTypes()` and `getRandomBoosterKind()` stay as they are, because the map holds real products only. Why: the plain set code must keep resolving for every existing caller, and the new names need keys.
*   **Modify** `forge-core/src/main/java/forge/StaticData.java` (`getBoosters()`, line 538) and **New** `forge-core/src/main/java/forge/util/storage/DistinctValueStorage.java`, a `StorageBase` subclass whose `iterator()` (`StorageBase.java:65-66`) returns each distinct template once, in key order, while `get(key)` still resolves both the plain code and code plus name. If the `map` field of `StorageBase` is private, make it protected. Why: the draftable template sits under two keys, and whole-registry walkers (`MakeCardEffect.java:83` picks a random booster; `QuestWinLoseController.java:544-548` offers each entry) would otherwise see Play sets twice. No caller changes.
*   **Modify, 33 files in** `forge-gui/res/editions/`. Add one `BoosterType=<name>` line directly after the `Booster=` line, and change nothing else. The first 21 (Play) go in Step 2a with the loader; the other 12 (Digital, Mystery, Playtest) go in Step 2b, a data-only commit (see Landing as stacked commits).
    *   `Play` (21): `Aetherdrift.txt`, `Avatar The Last Airbender.txt`, `Bloomburrow.txt`, `Duskmourn House of Horror.txt`, `Edge of Eternities.txt`, `Final Fantasy.txt`, `Foundations.txt`, `Innistrad Remastered.txt`, `Lorwyn Eclipsed.txt`, `Marvel Super Heroes.txt`, `Marvel's Spider-Man.txt`, `Modern Horizons 3.txt`, `Murders at Karlov Manor.txt`, `Outlaws of Thunder Junction.txt`, `Reality Fracture.txt`, `Secrets of Strixhaven.txt`, `Star Trek.txt`, `Tarkir Dragonstorm.txt`, `Teenage Mutant Ninja Turtles.txt`, `The Hobbit.txt`, `Through the Omenpaths.txt`.
    *   `Digital` (10): `Alchemy Aetherdrift.txt`, `Alchemy Bloomburrow.txt`, `Alchemy Duskmourn.txt`, `Alchemy Edge of Eternities.txt`, `Alchemy Lorwyn Eclipsed.txt`, `Alchemy Murders at Karlov Manor.txt`, `Alchemy Outlaws of Thunder Junction.txt`, `Alchemy Reality Fracture.txt`, `Alchemy Secrets of Strixhaven.txt`, `Alchemy Tarkir.txt`.
    *   `Mystery` (1): `Mystery Booster Commander Edition.txt`. `Playtest` (1): `The Zeta Set.txt`.
    *   Why: the data side of G6. The names follow the product: 14 cards with no `Alchemy` slot is Play, an online Alchemy set is Digital (so `Alchemy Murders at Karlov Manor.txt`, with 14 cards, is Digital), 20 cards from named sheets is Mystery and 7 cards is Playtest.
*   **Verify, no change expected** (they read the plain set code, which keeps resolving): `forge-core/src/main/java/forge/item/BoosterPack.java` (pack name becomes "Star Trek Play"), `forge-core/src/main/java/forge/item/generation/ChaosBoosterSupplier.java`, `forge-gui/src/main/java/forge/gamemodes/limited/ThemedChaosDraft.java`, `forge-gui/src/main/java/forge/gamemodes/quest/QuestUtilCards.java`, `forge-gui/src/main/java/forge/gamemodes/quest/QuestWinLoseController.java`, `forge-gui/src/main/java/forge/gamemodes/quest/QuestEventDraft.java`, `forge-gui-mobile/src/forge/adventure/util/AdventureOverrides.java`, `forge-gui-mobile/src/forge/adventure/util/CardUtil.java`, `forge-gui-mobile/src/forge/adventure/util/AdventureEventController.java`, `forge-gui-mobile/src/forge/adventure/data/AdventureEventData.java`, `forge-gui-mobile/src/forge/adventure/data/RewardData.java`, `forge-gui-mobile/src/forge/adventure/stage/ConsoleCommandInterpreter.java`. Other readers of the plain-code key, verified by reading only: `CardBlock.java`, `MetaSet.java`, `SealedCardPoolGenerator.java`, `QuestUtilUnlockSets.java`, `FatPack.java`, `BoosterBox.java` and `BoosterDraft.java:395`. Why: `BoosterTypeTest` checks plain-code resolution and opens one pack for each of the 33 sets through the plain code, which is the check that nothing broke; it does not test the callers one by one. Where a caller shows the pack name (the Quest shop and the Adventure shop), the new name "Star Trek Play" is expected.
*   **New** `forge-gui-desktop/src/test/java/forge/card/BoosterTypeTest.java` (TestNG; `import forge.net.TestUtils`, called in a `@BeforeClass` method; `TestUtils` is a final utility class, not a base class). It asserts rules that hold as data changes, not counts:
    *   Every edition code in `draftable-editions.txt` (Step 0) still has `hasBoosterTemplate()` true and still resolves through its plain set code in `getBoosters()`.
    *   Each of the 33 files exposes a template under the name in its `BoosterType=` line, and each Play file exposes a 14-card `Play` template.
    *   Star Trek: `getBoosterTemplate("Draft")` is null, `getBoosterTemplate()` returns the Play template, the plain code and the code plus `Play` both resolve, and `getAvailableBoosterTypes()` is `Play`.
    *   Iterating `getBoosters()` returns each template once (no Play set twice).
    *   `getNewestBoosterSet(today)` returns an edition that is Core or Expansion, not dated after `today`, with a draftable template, and for which a brute-force scan finds no newer edition meeting the same tests. It runs for 2026-12-14 (after Star Trek's date, 2026-11-13) and for 2026-11-12 (the day before it), so the second run must return a different set.
    *   No shipped edition without a `BoosterType=` line has both a `Wildcard` slot and 14 cards (the missing-label warning never fires on shipped data).
    *   Slot names: for each of the 31 files whose template is a `SealedTemplateWithSlots` (every file except Mystery and the Playtest file, which has no `BoosterSlots=`; if the Playtest file turns out to have one it joins them), every slot name used in its `Booster=` line is a key of `getNamedSlots()`, which holds exactly the slots declared in `BoosterSlots=` that have a section. A slot declared but unused (Star Trek's `EchoedPair`) is not checked. The Mystery file instead asserts that every `fromSheet("...")` name in its `Booster=` line resolves through `StaticData.instance().getPrintSheets()`. This test owns the loader-level slot check.
    *   One pack opens for each of the 33 sets through the plain set code.
    *   In Step 2a the test holds a constant `LABELLED_IN_2B` naming the 12 files that are labelled only in Step 2b; the "exposes a template" and "no unlabelled Wildcard-and-14-cards edition" checks skip them, and Step 2b deletes the constant.
    Why: this is the real-data test that catches loader mistakes (G13).

### Step 3: The model package (forge-gui, no Swing)

All under `forge-gui/src/main/java/forge/gamemodes/limited/setup/`, each a new file:

*   `PackSource.java`: a sealed interface with two records, `SetSource(String code)` and `CubeSource(String name)`. Why: one source per row.
*   `BoosterChoice.java`: a record `(String typeName, boolean generic)` with the constant `GENERIC` and `of(String typeName)`. Why: carries the "generic" mark and the fallback note.
*   `Field.java`: `Field<T>` with `T value()`, `boolean manual()`, and the factories `auto(T)` and `manual(T)`, used for the source and the booster type only. Why: these two fields cascade.
*   `PackRow.java`: `Field<PackSource> source()`, `Field<BoosterChoice> booster()` and `PickRule pick()`, which is null while the row uses its set default. Why: the row of the panel.
*   `StockMode.java`: `EACH_CARD_ONCE` and `EVERY_LISTED_COPY`. Why: G9.
*   `DraftSetup.java`: the mutable state (`List<PackRow> rows()`, `Integer pod()` with null meaning default, and a `StockMode` per cube) and the operations listed in the Technical Plan: `setSource(int, PackSource)`, `setBooster(int, BoosterChoice)`, `setPick(int, PickRule)`, `setPod(Integer)`, `addRow()`, `removeRow(int)`, `setStock(String, StockMode)`, `fillChaos(String theme, Random)`, `rerollAll(Random)` and `setShowAll(boolean)`. Each operation that can change a default returns an `Optional<String>`, the one-line note for the panel (empty when there is none). `resolve(SetCatalog, Date today)` returns the `ResolvedSetup`. Why: all UI edits go through here, so the cascade has one implementation.
*   `ResolvedSetup.java` and `ResolvedRow.java`: the immutable result of `resolve()`. `ResolvedSetup` has `int pod()`, `boolean podIsDefault()`, `List<ResolvedRow> rows()`, `String landSet()`, `String rankingsFile()` and `Map<String, StockMode> stock()`. `ResolvedRow` has `PackSource source()`, `String boosterName()`, `boolean boosterFellBack()`, `String fallbackNote()`, `PickRule pick()`, `boolean pickIsDefault()`, `boolean sourceManual()` and `boolean boosterManual()`. Why: a pure function that the UI renders and the planner consumes.
*   `SetCatalog.java` (interface, the only one in the package; it stays, decided in the Stage 9 review): `String newestBoosterSet(Date today)` (set code or null), `List<String> setsWithBoosters(boolean showAll)` (set codes), `List<String> boostersOf(String code)` (booster type names, in product order), `int recommendedPod(String code)`, `PickRule pickDefault(String code, int pod)`, `boolean cubeSingleton(String name)`, `int cubeNumPacks(String name)`, `List<String> cubeNames()` and `String landSetOf(PackSource source)` (set code or null). Why: lets the cascade, the defaults and `resolve()` run against fake data without the card database or GUI.
*   `StaticSetCatalog.java`: the real implementation over `StaticData` (`CardEdition.Collection`) and the cube list from a new public static method `BoosterDraft.getCubes()` (see below). Why: the one class that touches the card database for the cascade.
*   **Modify** `forge-gui/src/main/java/forge/gamemodes/limited/BoosterDraft.java` (this is the first of two commits that touch the file; the other is Step 4): add `public static List<CustomLimited> getCubes()`, which returns an unmodifiable copy of `customs` (package-private, line 82), filling it through the existing private `loadCustomDrafts()` (line 586) on first use, and returns an empty list and writes a line to `System.err` when the draft folder is missing. Why: `customs` and `loadCustomDrafts()` are not reachable from the setup package.
*   `PackPlanner.java`, `PlanResult.java`, `Problem.java`, `PlannedDraft.java`: validation and building as described in the Technical Plan. Members: `Problem` is a record `(int row, String slot, int needed, int available, boolean warning, String fix)`; `PlanResult` has `List<Problem> problems()`, `boolean hasErrors()` and `PlannedDraft draft()` (null when there is an error); `PlannedDraft` has `int pod()`, `List<PrebuiltRound> rounds()`, `List<PickRule> pickRules()`, `String landSet()`, `String rankingsFile()`, `String productName()`, `long seed()` and `List<String> log()`; `PackPlanner.plan(ResolvedSetup, long seed)` returns the `PlanResult`. The draw, in order:
    1.  **Set rows.** For each slot of the template, count the distinct eligible cards. For a template without named slots (`SealedTemplate`) the eligible cards are the sheet the slot's spec names, read through `BoosterGenerator.makeSheet(spec, cards)` (already `public static`, line 671). For a `SealedTemplateWithSlots` the slot's `Base=` sheet alone must hold at least the slot's count per pack (the `Replace=` entries only swap cards in with a weight), read through a new public static `BoosterGenerator.slotSheet(CardEdition, BoosterSlot)` that wraps the private `getPrintSheet` (line 60). A slot whose count is short is a problem. Then every pack is built with `BoosterGenerator.getBoosterPack(template, random)` (Step 1).
    2.  **Cube rows, "every listed copy".** Every pack is drawn with replacement from the cube's slots with the seeded `Random`.
    3.  **Cube rows, "each card once".** Rows that use the same cube share one pool of cube entries, each with its listed quantity counted as one in this mode. The slots of the cube's `Booster:` line are ordered by the number of distinct eligible cards, fewest first. For each slot in that order, for each pack of each row in row order and seat order, draw the slot's count from its eligible cards that are not yet used, shuffled with the seeded `Random`, and mark them used. If a slot has too few left the result is a problem with the slot and the counts.
    4.  **Chaos rows** are ordinary set rows once `fillChaos` has set their sources.
    The planner reads cards through the real sheet code, with no second card model. Why: G10.
*   `PrebuiltRound.java`: the `IUnOpenedProduct` over prebuilt packs, with `peekPacks()`. Why: the handoff decision.

The Chaos bag is a new `BagRandomizer` (Step 1) built in `DraftSetup.fillChaos` over the editions of the chosen theme, with the `Random` passed in. It shares no state with `ChaosBoosterSupplier`, whose bag is a private, unseeded field with no accessor.

Tests, all new. Pure logic, in `forge-gui/src/test/java/forge/gamemodes/limited/setup/`:

*   `DraftSetupShould.java`, with `FakeSetCatalog.java` next to it (TestNG, `forge-gui/src/test/java/forge/gamemodes/limited/setup/`): the fake holds three sets (`AAA`: Draft, pod 8, pick 1; `BBB`: Play and Collector boosters, pod 8; `SPD`: pod 4, pick 2) and two cubes (`Single`: Singleton true, `NumPacks` 3; `Five`: Singleton false, `NumPacks` 5). Cases: default of 3 rows; cascade of set and booster type down rows; a hand-set field stays; "follow row above"; row 1 cannot be removed; pick count never inherits; pod size change recomputes defaults and keeps a hand-set pod and hand-set counts; a note is returned when a pod default changes; `Five` enters as "every listed copy" and `Single` as "each card once", and removing the last row of a cube deletes its entry; `SPD` at pod 4 gives pick-2; `Five` chosen on row 1 gives 5 rows, chosen on row 2 changes no row count, and rows added or removed by hand afterward are kept; a 13th row is refused; Chaos fill and re-roll all (no repeat before every set appears once, with `new Random(42)`).
*   `ResolveShould.java`: booster fallback chain (play, draft, other, generic) with the note; cube rows use the cube layout; pod clamping to 2 to 8; the land set and rankings rule.
*   `PrebuiltRoundShould.java`: returns packs in order, throws after the last, `peekPacks()` does not consume.

Real data, in `forge-gui-desktop/src/test/java/forge/gamemodes/limited/setup/` (TestNG; each calls `TestUtils.ensureFModelInitialized()` in `@BeforeClass`, imported from `forge.net`). Test cubes are built in memory by `TestCubes.java` in the same directory, with `CustomLimited.parse(lines, storage)` over a hand-made `IStorage<Deck>`, because `CustomLimited.parse` (lines 124-127) falls back to the whole card database when the `DeckFile` is not found. Every test seed is `new Random(42)`.

*   `PackPlannerTest.java`:
    *   A set whose sheet is short for its slot reports a problem and builds no duplicate.
    *   `Cube Tutor 360 Pauper` (15 cards per pack, 360 cards) with 4 packs at pod 8 reports 480 needed and 360 available.
    *   `Cube Tutor 720` with 4 packs at pod 8 builds, and no card appears twice in the 32 packs.
    *   A rarity-slot cube builds.
    *   `TestCubes.small`: 12 cards each listed twice, layout `3 Any`, one pack at pod 8 (24 cards needed): passes in "every listed copy" mode and reports 24 needed and 12 available in "each card once" mode.
    *   `TestCubes.overlap`: 2 rares and 28 other cards, layout `14 Any, 1 Rare`, one pack at pod 2 (30 cards needed, 30 in the pool): builds, which only works if the `Rare` slot is drawn first. This case shows that scarcest-first handles this layout; it is not a guarantee for every overlap (see the exactness note in the Technical Plan).
    *   `TestCubes.twoPrintings`: 4 entries, two of them the same name in two printings, layout `2 Any`, one pack at pod 2: builds, which shows the two printings count as two cards.
    *   The pack-size warning: a 15-card pack at pod 8 with pick-2 warns; `FIRST_PICK` does not.
    *   All problems of a setup are reported together.
    *   The same seed gives the same packs, checked for every edition in `draftable-editions.txt` (two builds, equal packs); a missed `Random` call site in Step 1 fails here.
    *   The per-slot check over every edition in `draftable-editions.txt` reports no problem. A failure blocks the merge until that set's data is fixed or the policy is decided again before Step 3 merges.
*   `DraftSetupRealDataTest.java`: the Star Trek default builds 24 packs of 14 cards, one real cube builds a plan in both stock modes, `The Original Recipe Twobert` opens as 5 rows at pod 4, and every slot string used in the 33 files is accepted by the planner (the loader-level slot names are owned by `BoosterTypeTest`). This guards against the planner and `BoosterGenerator.makeSheet` disagreeing.

### Step 4: `BoosterDraft` and `LimitedPlayer` (forge-gui)

*   **Modify** `forge-gui/src/main/java/forge/gamemodes/limited/BoosterDraft.java`:
    *   Hold the pick rule per round as a list of `IntFunction<PickRule>` (pod size to rule). `setPickRules(List<PickRule>)` installs constants for the new path. The old path installs no list: `setDoublePick` and the old factories keep assigning `doublePickDuringDraft`, and a round beyond the end of the list (or an empty list) uses the legacy converter `podSize -> PickRule.fromLegacy(doublePickDuringDraft, podSize)` (a null field means `NEVER`), read on every call, so the order in which the old factories set the field and fill `product` does not matter. The round index is `nextBoosterGroup - 1` (`nextBoosterGroup` is incremented at the start of `startRound`). `doublePickDuringDraft`, `setDoublePick` and `getDoublePick()` keep their types and meaning, so `DraftPicksSelector`, `CLobby`, `NetworkEvent` and the mobile screens compile unchanged. `PICK_RULES`, `choosePicks()` and `picksLabel(DoublePick)` are unchanged. `DraftOptions.getPickRule(int)` (Step 1) serves the catalog default only.
    *   Add `PICK_CHOICES` (`PickRule.of(1)` to `of(4)` and `FIRST_PICK`) and `picksLabel(PickRule)` for the panel's Picks dropdown, plus the one key it needs, `lblDraftPicksN` ("{0} cards every pack"), in `forge-gui/res/languages/en-US.properties` and `es-ES.properties` (Step 5 lists it with the other new keys).
    *   Rewrite `keepsPackAfterPick` to take the pack: `keepsPackAfterPick(DraftPack pack)` returns `!pack.isEmpty() && pack.getPicksThisPass() < rule.picksForPass(pack.getPass())`, where `rule` is the current round's rule. The empty-pack check stays in both callers as well (offline `passPacks` discards an empty pack before asking; the host tests `!head.isEmpty()`). Pass 0 must reproduce today's behavior for `ALWAYS`, `WHEN_POD_SIZE_IS_4` and `FIRST_PICK` (today's code keys on `draftedThisRound` parity and `draftedThisRound == 1`), and `BoosterDraftPickRuleTest` checks it.
    *   Add `createDraft(PlannedDraft)`: pod size, the plan's rounds as `product`, the pick rules, `productName` from the plan, `shouldShowDraftLog` false (Conspiracy sets lose the draft log on this path; the old path sets it at `BoosterDraft.java:172` and `341`, and this is a known difference), then `LAND_SET_CODE[0]` and `CUSTOM_RANKINGS_FILE[0]` from the plan, then `initializeBoosters()`.
    *   Not changed: the static factory `createDraft(LimitedPoolType, CardBlock, String[], Integer)` (lines 318-331) ignores the caller's `numPlayers` when it differs from the recommended pod size (line 328 calls `setPodSize(getRecommendedPodSize())`). Read, not run. The new path does not use that factory and G12 keeps other entry points unchanged, so the bug is left for ticket 14.
    *   Why for the file: this is the draft engine. The old factories and their signatures stay.
*   **Modify** `forge-gui/src/main/java/forge/gamemodes/limited/DraftPack.java`: add `int pass` (0 for a new pack) and `int picksThisPass` (0), with `getPass()`, `getPicksThisPass()`, `countPick()` (adds one to `picksThisPass`) and `startNextPass()` (adds one to `pass` and sets `picksThisPass` to 0). They are not part of `equals`, and `DraftPackArrivedEvent` copies only the card list, so the network format does not change. Why: per-pack counters give the same answer offline and on the host, where seats do not pick in lockstep. The counters change as follows:

    | Event | Offline (`BoosterDraft`) | Host (`BoosterDraftHost`) | `pass` | `picksThisPass` |
    | --- | --- | --- | --- | --- |
    | Pack created | `initializeBoosters` | same | 0 | 0 |
    | A card is picked from the pack in hand (`LimitedPlayer.draftCard` removes it) | same | same | unchanged | +1 |
    | `draftCard` returns false (Agent of Acquisitions): the pack is kept whatever the rule says | pack stays in the queue | pack stays at the head | unchanged | +1 (the pick counts) |
    | The rule says keep (`keepsPackAfterPick(pack)` true) | `passPacks` re-enqueues the pack on the same seat through `receiveOpenedPack` (`BoosterDraft.java:779`) | the pack stays at the head and nothing is called | unchanged | unchanged |
    | Hand-off to another seat | in `passPacks`, when the receiving seat is not the sender | in `applyPickAndPass`, before `passToNext` | +1 | reset to 0 |
    | Last card handed to a Canal Dredger seat | counts as a hand-off | not handled by the host | +1 | reset to 0 |
    | The pack is empty | discarded in `passPacks` before the rule is asked | not kept and not passed | none | none |

    Packs queued on one seat each carry their own counters, so a seat holding several packs needs no per-seat state.
*   **Modify** `forge-gui/src/main/java/forge/gamemodes/limited/LimitedPlayer.java`: in `draftCard` (line 123), call `chooseFrom.countPick()` right after the card is removed from the pack (line 138). `draftedThisRound` keeps its meaning for the Conspiracy code (lines 302-304) and for `LimitedPlayerAI.java` (lines 170, 217, 229 and 238), and `newPack`, `receiveOpenedPack` and `passPack` are unchanged. Why: the pack, not the player, holds the counters.
*   **Modify** `forge-gui/src/main/java/forge/gamemodes/net/draft/BoosterDraftHost.java`: in `applyPickAndPass` (line 185) call `draft.keepsPackAfterPick(head)` instead of `keepsPackAfterPick(player)`, and call `head.startNextPass()` before `passToNext`. Why: the host and the offline loop must count a pass the same way.
*   **Verify, no change expected** `forge-gui/src/main/java/forge/gamemodes/limited/IBoosterDraft.java`, `forge-gui/src/main/java/forge/gamemodes/limited/CardRanker.java` and `forge-gui-desktop/src/main/java/forge/screens/deckeditor/controllers/CEditorWinstonProcess.java`. They read the static `LAND_SET_CODE` and `CUSTOM_RANKINGS_FILE` arrays (`CEditorWinstonProcess.java:174` reads one with no null check). The statics stay shared by every draft in a session, as today. `createDraft(PlannedDraft)` writes them only after the plan succeeded, so a failed plan cannot leave a stale value, and no null check is added.
*   **Verify, no change expected** `forge-gui/src/main/java/forge/gamemodes/net/NetworkEvent.java` (still reads and writes `DoublePick`).
*   **New** `forge-gui-desktop/src/test/java/forge/gamemodes/limited/BoosterDraftPickRuleTest.java` (TestNG, in package `forge.gamemodes.limited` so it can reach the protected constructor; `@BeforeClass` calls `TestUtils.ensureFModelInitialized()` because `BoosterDraft` uses `FModel` and AI picks use `CardRanker`; `@AfterMethod(alwaysRun = true)` clears the static land and rankings arrays): a draft built from a plan whose packs are small hand-made card lists: pick-1 and pick-2 passes, pick-3 with a 15-card pack, `FIRST_PICK` ends with one pick per pass after the first pass, a pack that runs out mid-pass moves on, a forced keep (`draftCard` returning false) counts as a pick, the per-round rule switches between rounds, and the old factories still pick with the converted single rule, at pod 4 and pod 8 for `WhenPodSizeIs4`, and after `setPodSize` changes the pod. The host path is covered by running the same draft through `BoosterDraftHost` with fake seats in the same test. Why: the engine change that affects every draft.

### Step 5: Localization (forge-gui resources)

*   **Modify** `forge-gui/res/languages/en-US.properties` (near lines 3281-3286, where the existing pick labels are) and `forge-gui/res/languages/es-ES.properties` (where es-ES already has the pick labels, near line 3153): add the keys below. The existing pick keys stay as they are and serve `picksLabel(PickRule)`: `of(1)` uses `lblDraftPicksOne` ("1 card"), `of(2)` uses `lblDraftPicksAlways` ("2 cards every pack"), `FIRST_PICK` uses `lblDraftPicksFirst` ("2 cards on first pick"), and `of(3)` and `of(4)` use the new `lblDraftPicksN`. The step comes after Step 4 in the build order, so `picksLabel(PickRule)` in Step 4 refers to `lblDraftPicksN` before it exists; Step 4 therefore adds that one key itself, and this step adds the rest.

    | Key | English | es-ES |
    | --- | --- | --- |
    | `lblDraftPicksN` (Step 4) | {0} cards every pack | {0} cartas por sobre |
    | `lblDraftSetupPod` | Players | Jugadores |
    | `lblDraftSetupSource` | Set or cube | Set o cubo |
    | `lblDraftSetupBooster` | Booster | Sobre |
    | `lblDraftSetupAddRow` | Add pack | Añadir sobre |
    | `lblDraftSetupRemoveRow` | Remove pack | Quitar sobre |
    | `lblDraftSetupShowAll` | Show all sets | Mostrar todos los sets |
    | `lblDraftSetupFill` | Fill with Chaos | Rellenar con Caos |
    | `lblDraftSetupReroll` | Re-roll all | Volver a sortear todo |
    | `lblDraftSetupTotal` | {0} packs, {1} cards | {0} sobres, {1} cartas |
    | `lblDraftSetupEstimate` | Needs about {0} cards from {1} | Necesita unas {0} cartas de {1} |
    | `lblDraftSetupFollows` | Follows the row above | Sigue la fila anterior |
    | `lblDraftSetupByHand` | Set by hand | Elegido a mano |
    | `lblDraftSetupBuilding` | Building packs... | Creando sobres... |
    | `lblDraftSetupStart` | Start draft | Empezar draft |
    | `lblDraftSetupStartAnyway` | Start anyway | Empezar de todos modos |
    | `lblDraftStartMatch` | Start match | Empezar partida |

    `lblDraftText1` ("In Draft mode, three booster packs are rotated around eight players.", shown in `VSubmenuDraft`) is no longer true for a setup of 2 to 12 packs, so its text changes to "Set up the packs and players below, start the draft, then play a match with your deck." in both files; `lblBuildorselectadeck` stays.
*   **Modify** `docs/How-to-Build-a-Cube.md` (line 48): replace "Click the New Booster Draft Game button, select the option Custom Cube, click OK, choose the cube you just created (remember, the name presented here is the value for the field Name you entered in the .draft file), and click OK again." with "In the first pack row, choose the cube you just created in the Set or cube column (remember, the name presented here is the value for the field Name you entered in the .draft file), then click Start draft. Forge sets the number of packs from the NumPacks field." Why: the old button and the Custom Cube chooser no longer exist.
*   No change to the other languages (de-DE, fr-FR, it-IT, ja-JP, ko-KR, pt-BR, ru-RU, zh-CN). `Localizer.getMessage` falls back to the English bundle for a missing key and prints a warning on stderr (`Localizer.java:84-114`; the warning prints only when the localizer is not silent), so those languages show English for the new strings. Why: other languages fall back to English until they are translated.

### Step 6: The desktop panel (forge-gui-desktop)

*   **New** `forge-gui-desktop/src/main/java/forge/screens/home/sanctioned/VDraftSetupPanel.java`: the Swing view, implementing `IDraftSetupView`. Layout, top to bottom: the pod size selector (`FComboBox<Integer>`, 2 to 8, with the "set by hand" marker); the row list in a `JScrollPane` showing about four rows, each row being, left to right, the row number, the state symbol (follows the row above, set by hand, or fell back, each with its tooltip), the source `FComboBox`, the booster `FComboBox`, the picks `FComboBox` (the `PICK_CHOICES` from Step 4) and a remove button (absent on row 1); below the list, Add row (disabled at 12 rows), the cubes strip, the fill menu and Show all sets; then the total line, the estimate line, the problem and warning list, and the Start draft / Start anyway button. Tab order follows that order: pod size, each row's controls top to bottom, Add row, cubes strip, fill menu, Show all sets, Start draft, then the deck list and Start match. Why: G1 and the layout decision.
*   **New** `forge-gui-desktop/src/main/java/forge/screens/home/sanctioned/IDraftSetupView.java`: the view interface the controller talks to: `showRows(List<ResolvedRow>)`, `showPod(int pod, boolean manual)`, `showTotals(String totalLine, String estimateLine)`, `showNote(String note)`, `showProblems(List<Problem> problems)`, `showState(StartState state)` (idle, building, problems, warnings, started), `setEditable(boolean)` and `setCubeNames(List<String>)`. The view calls back through `CDraftSetupPanel` methods named after the events (`onSourceChosen(int, PackSource)`, `onBoosterChosen`, `onPickChosen`, `onPodChosen`, `onAddRow`, `onRemoveRow`, `onFill`, `onRerollAll`, `onShowAll`, `onStart`). Why: the controller is tested with a fake view and no Swing.
*   **New** `forge-gui-desktop/src/main/java/forge/screens/home/sanctioned/CDraftSetupPanel.java`: the controller that holds the `DraftSetup`, turns events into model calls, runs `PackPlanner` on one single-thread background executor while edits are disabled, shows problems and warnings, and on success starts the draft on the Swing thread. Its constructor takes the view, the `SetCatalog`, the `PackPlanner`, the worker `Executor`, a UI `Executor` (`SwingUtilities::invokeLater` in production, a direct executor in the test), a `Supplier<Date>` for today, a `LongSupplier` for seeds and a `Predicate<PlannedDraft>` that starts the draft (returns false if it could not). Why: keeps logic out of the view, and these seams are what the test replaces.
*   **Modify** `forge-gui-desktop/src/main/java/forge/screens/home/sanctioned/VSubmenuDraft.java`: remove the "New Booster Draft Game" button (`btnBuildDeck`, lines 87 and 189) and its getter, and insert the panel above the deck list. The existing `btnStart` (a `StartButton`, line 52) keeps its icon and gets the caption "Start match" through the new `StartButton.setCaption`, with an `FLabel` of the same text above it. No import of `VSubmenuDraft` becomes unused (`FLabel` is still used by `lblInfo`). Why: G1.
*   **Modify** `forge-gui-desktop/src/main/java/forge/screens/home/StartButton.java`: add `setCaption(String)`, which sets the accessible name and the tooltip and leaves the icon alone. `StartButton` is shared by about 18 screens, so nothing else about it changes and the default accessible name "Start game" stays for them. Why: the button is icon-only, so "Start match" needs a place to live.
*   **Modify** `forge-gui-desktop/src/main/java/forge/screens/home/sanctioned/CSubmenuDraft.java`: remove `setupDraft` (lines 154-171), the binding at line 61 (`view.getBtnBuildDeck().setCommand(...)`), and these ten imports, each of which is used only inside `setupDraft` (counted by reading): `Singletons`, `BoosterDraft`, `LimitedPoolType`, `GuiChoose`, `FScreen`, `CDeckEditorUI`, `CEditorDraftingProcess`, `VProbabilities`, `VStatistics` and `DraftPicksSelector`. `Localizer` stays (used elsewhere). Change the focus fallback in `update()` at line 91 (`view.getBtnBuildDeck().requestFocusInWindow()`) to the new panel's Start draft button. In `initialize()` create the `CDraftSetupPanel` with the real seams and the current date; after a draft starts successfully, replace the setup with a fresh default, and while the user stays on the screen the edits persist. Keep the rest (deck list, opponent options, start match) as is. The start path that used the ten imports moves to `CDraftSetupPanel`, which starts `CEditorDraftingProcess` the way `setupDraft` does, minus `DraftPicksSelector`. `DraftPicksSelector`, `CLobby` and `LimitedPoolType` stay: the network lobby and the old factories still use them. Why: the old chooser leaves the submenu.
*   **Verify, no change expected** `forge-gui-mobile/src/forge/screens/limited/NewDraftScreen.java:53` and `forge-gui-mobile/src/forge/screens/online/OnlineLobbyScreen.java:290`. Neither is touched by this design. The Maven build is the check.
*   **Verify, no change expected** `forge-gui-desktop/src/main/java/forge/screens/deckeditor/controllers/CEditorDraftingProcess.java`, `CEditorNetworkDraft.java`, `CEditorQuestDraftingProcess.java`: they only use the `lblDraftPicks` caption.
*   **New** `forge-gui-desktop/src/test/java/forge/screens/home/sanctioned/CDraftSetupPanelTest.java` (TestNG): tests `CDraftSetupPanel` with a fake `IDraftSetupView`, the fake `SetCatalog`, a direct executor for both the worker and the UI, a fixed date and fixed seeds, so it needs no card database and never creates a Swing component. Cases: Start with a bad plan shows the problem list and does not start; a plan with only a pack-size warning shows "Start anyway" and the second click starts; editing is refused while building; the default panel starts with no edits; a second Start click while building is ignored. Why: the click path (CUJ 1 to 3) without a window.

### Step 7: Tickets and notes

*   **Modify** `egm-tickets/README.md` and `egm-tickets/01-draft-setup-flow.md`: add under each ticket's title the line `Status: designed in docs/designs/draft-setup-flow.md (setup panel, pod size 2 to 8, mixed rows, pick count 1 to 4 or FirstPick per row, BoosterType= names); the rest stays tabled.` to tickets 01, 10, 11, 12 and 14, with the ticket's own wording of what remains. Why: the tickets are the project's record, and the old text says these items are tabled.
*   **Modify** `egm-tickets/10-custom-booster-types.md`: record that exact matching of cards to overlapping slots for stock cubes moved here from this design, with the `Problem` record shape and the "scarcest slot first" draw that the first release ships.
*   **Modify** `egm-tickets/11-pick-rules-per-pack.md` (it already has uncommitted edits in the working tree; this step builds on them and its commit includes them): align it with the decisions in this design (`FirstPick` stays as a pick value, pick count never inherits).
*   **Modify** `egm-tickets/12-pod-size-and-mixed-rows.md` and `egm-tickets/14-network-quest-adventure-callers.md`: record that pod size and mixed rows are in the first release. In ticket 14, record that the network event still carries `DoublePick` and its tag and view move to `PickRule` there (the per-round tag list, `NetworkEventView.serialVersionUID`, `DraftPicksSelector`, `CLobby`), and that the static factory `BoosterDraft.createDraft(LimitedPoolType, CardBlock, String[], Integer)` ignores the caller's `numPlayers`.
*   No change to `docs/Creating-a-custom-Set.md`: it has no section on booster keys, so `BoosterType=` is documented in the design file only. Add one when a doc for edition keys exists.

### Logging and verification hooks

*   `BoosterDraft.createDraft(PlannedDraft)` and `PackPlanner` write the one-line-per-round record from section 6 of the Technical Plan to the existing draft log (`addLog`) and to stdout in dev mode (`ForgePreferences.DEV_MODE`). The line includes the seed.
*   `PackPlanner` problems carry the row, the slot, the numbers, and the fix text, so a bug report from the panel identifies the row and slot that failed.

### Landing as stacked commits, and rollback

The work lands as one pull request made of stacked commits (author decision). One commit per step, in step order. What to watch for on each:

1.  **Step 0 (baseline).** It must be committed first and must pass on unchanged code. The golden values and the draftable-editions list are only a baseline if they were taken before any other commit. The timings go in the pull request description, not in a test.
2.  **Step 1 (`PickRule`, `BagRandomizer`, seedable generation).** No behavior change: the new `Random` overloads are called by the old signatures with `MyRandom.getRandom()`. Watch that `BagRandomizer`'s existing callers (`ChaosBoosterSupplier`) still get its current unseeded behavior, that no `MyRandom` call on the pack path is left behind (the seed test in Step 3 finds it), and that the new forge-gui tests are named `*Should` (see below).
3.  **Step 2a (loader and the 21 Play files).** The first visible change: shop pack names for Play sets read "Star Trek Play" instead of "Star Trek Draft". Put it in the release notes. Watch that the template read from `Booster=` is still built as `SealedTemplateWithSlots`, that the plain set code still resolves for every reader, and that `getBoosters()` iterates each template once. `BoosterTypeTest` carries the `LABELLED_IN_2B` constant in this commit.
4.  **Step 2b (`BoosterType=` in the other 12 files: Digital, Mystery, Playtest).** Data only, in its own commit so it can be dropped or deferred without touching code. It deletes the `LABELLED_IN_2B` constant from `BoosterTypeTest`.
5.  **Step 3 (model package).** Nothing calls it until Step 6, so a reviewer cannot see it work. Its tests ship in the same commit. Watch that no class in the package imports Swing or libGDX. Outside the package, this step touches `BoosterDraft.getCubes()`, `BoosterGenerator.slotSheet` and nothing else, and Step 4 (`createDraft(PlannedDraft)`) is the first caller of the package, so the revert of Step 6 stays small.
6.  **Step 4 (engine).** It changes the pick loop for every draft, including Quest, Adventure, sealed and network drafts, so it stays alone in its commit for bisecting. Run the old-factory regression (a real set at pick-1 and pick-2, Double Masters at `FIRST_PICK`) and `BoosterDraftGoldenTest` before moving on.
7.  **Step 5 (localization).** Strings only.
8.  **Step 6 (panel).** The only commit that changes what a user sees in the Draft submenu. Reverting this commit alone restores the old submenu: steps 1 to 5 leave it working, `DraftPicksSelector`, `CLobby` and `NetworkEvent` were never touched, and the old `setupDraft` comes back with the revert. The commit removes `setupDraft`, so it must also keep the old chooser classes (`LimitedPoolType`, `DraftPicksSelector`) in the tree for the other callers.
9.  **Step 7 (tickets and notes).** Text only.

For every commit:

*   Run the full build, `mvn -q -DskipTests install`, not just the module touched. The mobile screens compile against `BoosterDraft` and `CardEdition`. `git rebase --exec` with that command checks each commit.
*   Check surefire's output for each new forge-gui test. forge-gui's surefire runs only classes named `*Should`, so a test named `*Test` there is never run.
*   forge-gui-desktop's surefire uses its default patterns (`*Test`, `Test*`, `*Tests`, `*TestCase`), so new desktop tests are named `*Test` (a `*Should` class there would not run), and a slow real-data test slows every later build. Keep the golden and real-data tests small and record the `TestUtils.ensureFModelInitialized()` boot time in the pull request.
*   Tests that start a draft write the static `IBoosterDraft.LAND_SET_CODE` and `CUSTOM_RANKINGS_FILE` arrays. Clear them in `@AfterMethod(alwaysRun = true)` (TestNG; `@After` does not exist there), so test order cannot change a result.
*   Checkstyle runs in the Maven build and fails it on an unused import (`checkstyle.xml:20`, `pom.xml:317-326`). It also bans `.toList()` and applies brace rules to the main sources of forge-core, forge-game, forge-ai and forge-gui, which includes the new setup package. Fix violations in the commit that introduced them, not in a final cleanup commit.

If Step 6 is reverted, nothing else needs to move: no tag, view or serialized class changed. If Step 2a is reverted, the shop names return to "Draft" and the `BoosterType=` data lines of Steps 2a and 2b can stay, because the old loader reads the metadata section only through named `metadata.get(...)` calls (`CardEdition.java`, around lines 862-884 and 847-851) and never iterates its keys, so it ignores an unknown `BoosterType=` line (read, not run). The data lines can still be dropped with the loader if a reviewer prefers a clean revert.

### Verification Plan

*   **Compilation/Build:** `mvn -q -DskipTests install` from the repository root. It compiles every module, including forge-core, forge-gui, forge-gui-mobile and forge-gui-desktop.
*   **Unit tests (no card database):** `mvn -q -pl forge-gui -am test` runs the forge-gui tests, which are named `*Should` because forge-gui's surefire configuration includes only `**/*Should.java`: `PickRuleShould`, `BagRandomizerShould`, `DraftSetupShould`, `ResolveShould` and `PrebuiltRoundShould`. `-am` rebuilds forge-core.
*   **Real-data tests:** `mvn -q -pl forge-gui-desktop -am test -Dtest=BoosterTypeTest,PackPlannerTest,DraftSetupRealDataTest,BoosterDraftPickRuleTest,BoosterDraftGoldenTest,CDraftSetupPanelTest -Dsurefire.failIfNoSpecifiedTests=false`. The first five boot the card database through `TestUtils.ensureFModelInitialized()`. They must pass for all 21 play files, the Digital, Mystery and Playtest files, a real cube in both stock modes, every real slot string in the 33 files, and the pick-rule engine cases.
*   **Golden regression:** `BoosterDraftGoldenTest` (Step 0) checks that the old path still produces the same pack shapes and the same keep sequence as before the change.
*   **Static analysis:** the Maven build already runs checkstyle (`checkstyle.xml`, configured in the root `pom.xml`); the build must stay free of new violations.
*   **Test approach.** The cascade, `resolve()`, the fills and `PrebuiltRound` are tested without a card database or GUI: the cascade reads set data through `SetCatalog`, with a fake (decided in the Stage 9 review; the interface stays). The planner and the loader boot the real data with `TestUtils.ensureFModelInitialized()` (`forge-gui-desktop/src/test/java/forge/net/TestUtils.java:41`); Step 0 records its boot time in the pull request.
*   **Coverage:** no numeric target. The reviewer checks by reading that a test method names each branch of the cascade (hand-set, follow-above, cube row, fallback step), each pick-rule conversion case and each step of the stock draw.
*   **Manual:** start the desktop app, open the Draft submenu, and check CUJs 1 to 5 (also walk the whole panel with Tab and Enter only): the default draft in two clicks, a Spider-Man draft with pod 4 and pick-2, a stock-cube failure listing the short slot, Chaos fill with re-roll all, and The Original Recipe Twobert opening as 5 rows. Also open a Double Masters draft through the old lobby and confirm "2 cards on first pick", and open a Quest shop to confirm "Star Trek Play" appears.
*   **Measures:** confirm-to-first-pack time for the default draft and for a 4-pack, 8-seat draft of `Cube Tutor 720` and a 12-row, 8-seat draft of one set; each must be within 20 percent of the baseline recorded in Step 0 (or, for the cube, after Step 3).

**Test map**

| Test class | Module | Needs the card database | Covers |
| --- | --- | --- | --- |
| `PickRuleShould`, `BagRandomizerShould` | forge-gui | no | pick values and legacy conversion; seeded bag |
| `DraftSetupShould`, `ResolveShould` | forge-gui | no (fake `SetCatalog`) | cascade, defaults, fills, `resolve()` rules |
| `PrebuiltRoundShould` | forge-gui | no | pack handoff contract |
| `BoosterTypeTest` | forge-gui-desktop | yes | loader, names, lookups, one entry per template, newest set, slot names, one pack per file |
| `PackPlannerTest` | forge-gui-desktop | yes | per-slot check (also over every edition), stock draw, printing identity, warnings, same seed same packs for every edition |
| `DraftSetupRealDataTest` | forge-gui-desktop | yes | Star Trek default, real cube in both modes, every real slot string |
| `BoosterDraftPickRuleTest`, `BoosterDraftGoldenTest` | forge-gui-desktop | yes | engine pick loop (offline and host); baseline pack shapes and keep sequence |
| `CDraftSetupPanelTest` | forge-gui-desktop | no (fake view) | Start states and the click path |

--------------------------------------------------------------------------------

*Drafted with EGM*
