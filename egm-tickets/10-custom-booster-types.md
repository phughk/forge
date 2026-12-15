# Ticket 10: Custom booster types, slot filters and presets

Run `/egm:egm-brainstorm` with the following concept. Do this after ticket 01 has shipped pack rows, the cascade and the default.

## Concept

Ticket 01 lets a pack row use a set-defined booster (play, draft, set, collector) or the generic 10/3/1/1 booster. This ticket adds user-made booster types. The user opens an editor, sets a slot count and a filter per slot, names the type, and saves it. The type can then be applied to any pool: a set or a cube. Official and custom types are told apart by a symbol (an asterisk), not by colour alone.

## Decisions already taken (do not reopen without a reason)

- **Separate storage.** Presets go in a new directory under `USER_DIR` (see `ForgeConstants.java`), with a new extension and a `Version=` key on the first line. They do not extend the `.draft` format. Reason: `loadCustomDrafts` treats every `*.draft` file in `DRAFT_DIR` as a cube, and `CustomLimited` has a pinned `serialVersionUID`.
- **Old builds ignore the directory.** An unknown version, or an unknown filter key, loads with a named warning in the UI and never crashes.
- **A saved draft keeps a copy of the resolved slots**, so editing or deleting a preset later does not change or break a past draft.
- **Filter language.** Keep the existing slot string language (`BoosterGenerator.makeSheet`, `buildExtraPredicate`) and add mana value and type (type, subtype, supertype) operators.
- **Scryfall-style queries are wanted, with a limit.** They apply only to the selected pool (the chosen set or cube), never to all cards. Support a named subset first: colour, colour identity, type, mana value, rarity, name and oracle text. An unsupported key is an error that names the key. It is never ignored. The repo has no Scryfall query parser today (Scryfall appears only in image download, set sync and deck recognition), so this is new code.
- **Validation** follows ticket 01: it runs when the user confirms, not on every edit. The editor shows the same row/slot/needed/available errors.
- **Rarity ratio.** A plain "rarity in {rare, mythic}" filter loses the 2:1 rare to mythic ratio that comes from copies in the sheet. Keep a way to say "rare or mythic, weighted as in the set".

## Starting points in the code

- `forge-core/src/main/java/forge/item/generation/BoosterGenerator.java` (`makeSheet`, `buildExtraPredicate`), `UnOpenedProduct`, `SealedTemplate`
- `forge-gui/src/main/java/forge/gamemodes/limited/CustomLimited.java` (existing `Booster:` slot lines)
- `AdvancedSearch` filter code in the item manager (one reviewer thought it might serialize to stable text; nobody checked)
- `ForgeConstants.DRAFT_DIR`, `USER_DIR`

## Questions to drill into

- Does the editor need Scryfall syntax in the first version of the editor, or only the string language plus mana value and type?
- Can a preset be exported and shared as a text file or a one-line string?
- What happens when a preset names a property a pool lacks, such as a rarity slot applied to a cube whose cards all have no useful rarity?
- Do built-in types (play, draft, collector) appear in the editor as copyable starting points?

## Likely objections to prepare for

- A slot filter is a feature a small group will use. Is it worth a new file format that needs versioning forever?
- `SealedTemplate.equals` and `hashCode` call `name.equals` and `name.hashCode`, and the generic templates have a null name. Storing templates in a map or set throws.
- Partial Scryfall support gives packs that look right and are wrong. How are unsupported keys made loud?

## Status

Partly covered by `docs/designs/draft-setup-flow.md`: named booster types (`BoosterType=`) ship there. Moved into this ticket from the design: exact matching of cards to overlapping slots for stock cubes. The first release ships a "scarcest slot first" draw that can report a failure a full matching would avoid, and a `Problem` record `(row, slot, needed, available, warning, fix)` whose shape this ticket must not change.
