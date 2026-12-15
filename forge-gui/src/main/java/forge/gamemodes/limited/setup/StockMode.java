package forge.gamemodes.limited.setup;

/** How a cube's cards are used across the packs of a draft. */
public enum StockMode {
    /** Each card of the cube file appears in at most one pack of the draft. */
    EACH_CARD_ONCE,
    /** Packs are drawn independently, so a card can appear in many packs, weighted by its listed quantity. */
    EVERY_LISTED_COPY
}
