package forge.gamemodes.limited.setup;

/** Where one row's packs come from: a set or a cube. */
public sealed interface PackSource permits PackSource.SetSource, PackSource.CubeSource {
    record SetSource(String code) implements PackSource { }

    record CubeSource(String name) implements PackSource { }

    default boolean isCube() {
        return this instanceof CubeSource;
    }
}
