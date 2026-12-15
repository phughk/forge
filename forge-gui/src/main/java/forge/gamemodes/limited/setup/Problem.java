package forge.gamemodes.limited.setup;

/** A reason a setup cannot be built (or, with {@code warning}, will build with a caveat). */
public record Problem(int row, String slot, int needed, int available, boolean warning, String fix) {
    @Override
    public String toString() {
        return "Row " + (row + 1) + (slot == null || slot.isEmpty() ? "" : ", " + slot)
                + ": needs " + needed + ", has " + available + ". " + fix;
    }
}
