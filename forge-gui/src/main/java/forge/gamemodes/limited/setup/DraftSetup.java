package forge.gamemodes.limited.setup;

import forge.card.PickRule;
import forge.gamemodes.limited.setup.PackSource.CubeSource;
import forge.gamemodes.limited.setup.PackSource.SetSource;

import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;

/**
 * The state of the booster draft setup panel: the shared {@link PackRows} plus the pod size and the
 * pick rules. Every edit goes through here, so the cascade has one implementation. Operations that
 * change a default return a one-line note for the panel.
 */
public final class DraftSetup {
    public static final int MAX_ROWS = PackRows.MAX_ROWS;
    public static final int MIN_POD = 2;
    public static final int MAX_POD = 8;
    public static final int DEFAULT_ROWS = PackRows.DEFAULT_ROWS;

    private final SetCatalog catalog;
    private final PackRows packRows;
    private Integer pod = null;

    private DraftSetup(SetCatalog catalog, PackRows packRows) {
        this.catalog = catalog;
        this.packRows = packRows;
    }

    /** Three packs of the newest set that can be drafted as of {@code today}. */
    public static DraftSetup createDefault(SetCatalog catalog, Date today) {
        return new DraftSetup(catalog, PackRows.createDefault(catalog, today));
    }

    // ---- reads

    public List<PackRow> rows() {
        return packRows.rows();
    }

    /** The hand-set pod size, or null while it follows the default. */
    public Integer pod() {
        return pod;
    }

    public boolean showAll() {
        return packRows.showAll();
    }

    public Map<String, StockMode> stock() {
        return packRows.stock();
    }

    // ---- edits

    public Optional<String> addRow() {
        return withPodNote(() -> packRows.addRow());
    }

    public Optional<String> removeRow(int i) {
        return withPodNote(() -> packRows.removeRow(i));
    }

    public Optional<String> setSource(int i, PackSource source) {
        return withPodNote(() -> packRows.setSource(i, source));
    }

    public Optional<String> setBooster(int i, BoosterChoice choice) {
        return withPodNote(() -> packRows.setBooster(i, choice));
    }

    /** @param rule the pick rule, or null to use the set's default */
    public Optional<String> setPicks(int i, PickRule rule) {
        return withPodNote(() -> packRows.setPicks(i, rule));
    }

    public Optional<String> usePicksDefault(int i) {
        return setPicks(i, null);
    }

    /** Makes a field of row {@code i} follow the row above again. Row 1 has nothing above it. */
    public Optional<String> followAbove(int i, PackRows.FieldKind kind) {
        return withPodNote(() -> packRows.followAbove(i, kind));
    }

    /** @param players 2 to 8, or null to follow the default */
    public Optional<String> setPod(Integer players) {
        if (players != null && (players < MIN_POD || players > MAX_POD)) {
            throw new IllegalArgumentException("Players must be " + MIN_POD + " to " + MAX_POD + ": " + players);
        }
        return withPodNote(() -> {
            pod = players;
            return Optional.empty();
        });
    }

    public Optional<String> usePodDefault() {
        return setPod(null);
    }

    public Optional<String> setStock(String cube, StockMode mode) {
        return packRows.setStock(cube, mode);
    }

    public void setShowAll(boolean showAll) {
        packRows.setShowAll(showAll);
    }

    /** Gives every row a set drawn from {@code editionCodes}, each set once before any repeats. */
    public Optional<String> fillChaos(List<String> editionCodes, Random random) {
        return withPodNote(() -> packRows.fillChaos(editionCodes, random));
    }

    /** Draws every row again from the same bag. */
    public Optional<String> rerollAll() {
        return withPodNote(() -> packRows.rerollAll());
    }

    /** One row per pack of a block, each with its own set. Rows beyond the cap are dropped. */
    public Optional<String> fillBlock(List<String> packSetCodes) {
        return withPodNote(() -> packRows.fillBlock(packSetCodes));
    }

    /** Uses a cube for the first row, which also sets the number of packs from the cube's file. */
    public Optional<String> fillImport(String cube) {
        return withPodNote(() -> packRows.fillImport(cube));
    }

    // ---- resolve

    /** The effective values of every row after the cascade. Pure: it changes nothing. */
    public ResolvedSetup resolve() {
        int effectivePod = pod != null ? pod : defaultPod(packRows.firstSource());
        return new ResolvedSetup(effectivePod, pod == null,
                Collections.unmodifiableList(packRows.resolveRows(effectivePod)),
                catalog.landSetOf(packRows.firstSource()), packRows.cubeRankings(),
                Collections.unmodifiableMap(new java.util.TreeMap<>(packRows.stock())));
    }

    private int defaultPod(PackSource first) {
        int recommended = first instanceof CubeSource cube
                ? catalog.cubePod(cube.name())
                : catalog.recommendedPod(((SetSource) first).code());
        return Math.max(MIN_POD, Math.min(MAX_POD, recommended));
    }

    // ---- internals

    /**
     * Runs an edit of the rows or the pod, and adds a note when the default pod changed because of it.
     * The row operation's own note, if any, comes first.
     */
    private Optional<String> withPodNote(java.util.function.Supplier<Optional<String>> change) {
        int before = resolve().pod();
        Optional<String> own = change.get();
        int after = resolve().pod();
        if (pod == null && before != after) {
            String note = "Players is now " + after + ", the recommended size for the first pack.";
            return Optional.of(own.map(o -> o + " " + note).orElse(note));
        }
        return own;
    }
}
