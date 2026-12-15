package forge.gamemodes.limited.setup;

import forge.card.PickRule;

import java.util.Date;
import java.util.List;
import java.util.Optional;
import java.util.Random;

/**
 * The state of the Winston setup panel: the shared {@link PackRows} and the number of players. It
 * has no pick rules, because a Winston turn takes a whole pile.
 */
public final class WinstonSetup {
    public static final int MIN_POD = 2;
    public static final int MAX_POD = 8;
    public static final int DEFAULT_POD = 2;

    private final PackRows packRows;
    private int pod = DEFAULT_POD;

    private WinstonSetup(PackRows packRows) {
        this.packRows = packRows;
    }

    public static WinstonSetup createDefault(SetCatalog catalog, Date today) {
        return new WinstonSetup(PackRows.createDefault(catalog, today));
    }

    public List<PackRow> rows() {
        return packRows.rows();
    }

    public int pod() {
        return pod;
    }

    public boolean showAll() {
        return packRows.showAll();
    }

    public java.util.Map<String, StockMode> stock() {
        return packRows.stock();
    }

    public Optional<String> addRow() {
        return packRows.addRow();
    }

    public Optional<String> removeRow(int i) {
        return packRows.removeRow(i);
    }

    public Optional<String> setSource(int i, PackSource source) {
        return packRows.setSource(i, source);
    }

    public Optional<String> setBooster(int i, BoosterChoice choice) {
        return packRows.setBooster(i, choice);
    }

    public Optional<String> followAbove(int i, PackRows.FieldKind kind) {
        return packRows.followAbove(i, kind);
    }

    /** @param players 2 to 8 */
    public Optional<String> setPod(int players) {
        if (players < MIN_POD || players > MAX_POD) {
            throw new IllegalArgumentException("Players must be " + MIN_POD + " to " + MAX_POD + ": " + players);
        }
        pod = players;
        return Optional.empty();
    }

    public Optional<String> setStock(String cube, StockMode mode) {
        return packRows.setStock(cube, mode);
    }

    public void setShowAll(boolean showAll) {
        packRows.setShowAll(showAll);
    }

    public Optional<String> fillChaos(List<String> editionCodes, Random random) {
        return packRows.fillChaos(editionCodes, random);
    }

    public Optional<String> rerollAll() {
        return packRows.rerollAll();
    }

    public Optional<String> fillBlock(List<String> packSetCodes) {
        return packRows.fillBlock(packSetCodes);
    }

    public Optional<String> fillImport(String cube) {
        return packRows.fillImport(cube);
    }

    /** Every row takes one pick, because Winston does not pass packs around. */
    public ResolvedSetup resolve(SetCatalog catalog) {
        List<ResolvedRow> rows = new java.util.ArrayList<>();
        for (ResolvedRow row : packRows.resolveRows(pod)) {
            rows.add(new ResolvedRow(row.source(), row.boosterName(), row.generic(), row.boosterFellBack(),
                    row.fallbackNote(), PickRule.of(1), true, row.sourceManual(), row.boosterManual()));
        }
        return new ResolvedSetup(pod, false, java.util.Collections.unmodifiableList(rows),
                catalog.landSetOf(packRows.firstSource()), packRows.cubeRankings(),
                java.util.Collections.unmodifiableMap(new java.util.TreeMap<>(packRows.stock())));
    }
}
