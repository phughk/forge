package forge.gamemodes.limited.setup;

/** A cascading row field: a value and whether the user set it by hand. */
public record Field<T>(T value, boolean manual) {
    public static <T> Field<T> auto(T value) {
        return new Field<>(value, false);
    }

    public static <T> Field<T> manual(T value) {
        return new Field<>(value, true);
    }
}
