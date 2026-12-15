package forge.gamemodes.limited.setup;

/** The booster type a row wants: a product name of the set ("Play", "Draft", ...) or the generic layout. */
public record BoosterChoice(String typeName, boolean generic) {
    public static final BoosterChoice GENERIC = new BoosterChoice("", true);
    public static final BoosterChoice PLAY = of("Play");

    public static BoosterChoice of(String typeName) {
        return new BoosterChoice(typeName, false);
    }
}
