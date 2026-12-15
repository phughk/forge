package forge.gamemodes.limited.setup;

import forge.card.PickRule;
import forge.gamemodes.limited.setup.PackSource.CubeSource;
import forge.gamemodes.limited.setup.PackSource.SetSource;
import forge.util.BagRandomizer;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.TreeMap;

/**
 * The state of the draft setup panel: pack rows, pod size and cube stock modes. Every edit goes
 * through here, so the cascade has one implementation. Operations that change a default return a
 * one-line note for the panel.
 */
public final class DraftSetup {
    public static final int MAX_ROWS = 12;
    public static final int MIN_POD = 2;
    public static final int MAX_POD = 8;
    public static final int DEFAULT_ROWS = 3;

    public enum FieldKind { SOURCE, BOOSTER }

    private final SetCatalog catalog;
    private final List<PackRow> rows = new ArrayList<>();
    private Integer pod = null;
    private final Map<String, StockMode> stock = new TreeMap<>();
    private boolean showAll = false;
    private BagRandomizer<String> chaosBag = null;
    private List<String> notes = new ArrayList<>();

    private DraftSetup(SetCatalog catalog) {
        this.catalog = catalog;
    }

    /** Three packs of the newest set that can be drafted as of {@code today}. */
    public static DraftSetup createDefault(SetCatalog catalog, Date today) {
        String code = catalog.newestBoosterSet(today);
        if (code == null) {
            List<String> any = catalog.setsWithBoosters(false);
            if (any.isEmpty()) {
                throw new IllegalStateException("No set with booster data to start from");
            }
            code = any.get(0);
        }
        DraftSetup setup = new DraftSetup(catalog);
        for (int i = 0; i < DEFAULT_ROWS; i++) {
            setup.rows.add(new PackRow(Field.auto(new SetSource(code)), Field.auto(BoosterChoice.PLAY), null));
        }
        return setup;
    }

    // ---- reads

    public List<PackRow> rows() {
        return Collections.unmodifiableList(rows);
    }

    /** The hand-set pod size, or null while it follows the default. */
    public Integer pod() {
        return pod;
    }

    public boolean showAll() {
        return showAll;
    }

    public Map<String, StockMode> stock() {
        return Collections.unmodifiableMap(stock);
    }

    // ---- edits

    public Optional<String> addRow() {
        if (rows.size() >= MAX_ROWS) {
            return Optional.of("A draft has at most " + MAX_ROWS + " packs.");
        }
        return edit(() -> rows.add(copyOfLast()));
    }

    public Optional<String> removeRow(int i) {
        if (i == 0) {
            return Optional.of("The first pack cannot be removed.");
        }
        if (rows.size() <= 1) {
            return Optional.of("A draft needs at least one pack.");
        }
        return edit(() -> rows.remove(i));
    }

    public Optional<String> setSource(int i, PackSource source) {
        return edit(() -> {
            rows.set(i, rows.get(i).withSource(Field.manual(source)));
            if (i == 0 && source instanceof CubeSource cube) {
                applyCubePackCount(cube.name());
            }
        });
    }

    public Optional<String> setBooster(int i, BoosterChoice choice) {
        return edit(() -> rows.set(i, rows.get(i).withBooster(Field.manual(choice))));
    }

    /** @param rule the pick rule, or null to use the set's default */
    public Optional<String> setPicks(int i, PickRule rule) {
        return edit(() -> rows.set(i, rows.get(i).withPick(rule)));
    }

    public Optional<String> usePicksDefault(int i) {
        return setPicks(i, null);
    }

    /** Makes a field of row {@code i} follow the row above again. Row 1 has nothing above it. */
    public Optional<String> followAbove(int i, FieldKind kind) {
        if (i == 0) {
            return Optional.of("The first pack has no pack above it to follow.");
        }
        return edit(() -> {
            PackRow row = rows.get(i);
            rows.set(i, kind == FieldKind.SOURCE
                    ? row.withSource(Field.auto(row.source().value()))
                    : row.withBooster(Field.auto(row.booster().value())));
        });
    }

    /** @param players 2 to 8, or null to follow the default */
    public Optional<String> setPod(Integer players) {
        if (players != null && (players < MIN_POD || players > MAX_POD)) {
            throw new IllegalArgumentException("Players must be " + MIN_POD + " to " + MAX_POD + ": " + players);
        }
        return edit(() -> pod = players);
    }

    public Optional<String> usePodDefault() {
        return setPod(null);
    }

    public Optional<String> setStock(String cube, StockMode mode) {
        if (stock.containsKey(cube)) {
            stock.put(cube, mode);
        }
        return Optional.empty();
    }

    public void setShowAll(boolean showAll) {
        this.showAll = showAll;
    }

    /** Gives every row a set drawn from {@code editionCodes}, each set once before any repeats. */
    public Optional<String> fillChaos(List<String> editionCodes, Random random) {
        if (editionCodes.isEmpty()) {
            return Optional.of("No sets match that theme.");
        }
        return edit(() -> {
            chaosBag = new BagRandomizer<>(editionCodes.toArray(new String[0]), random);
            redrawAll();
        });
    }

    /** Draws every row again from the same bag. */
    public Optional<String> rerollAll() {
        if (chaosBag == null) {
            return Optional.empty();
        }
        return edit(this::redrawAll);
    }

    /** One row per pack of a block, each with its own set. Rows beyond the cap are dropped. */
    public Optional<String> fillBlock(List<String> packSetCodes) {
        if (packSetCodes.isEmpty()) {
            return Optional.empty();
        }
        return edit(() -> {
            chaosBag = null;
            PackRow first = rows.get(0);
            rows.clear();
            for (int i = 0; i < Math.min(packSetCodes.size(), MAX_ROWS); i++) {
                Field<BoosterChoice> booster = i == 0 ? first.booster() : Field.auto(first.booster().value());
                rows.add(new PackRow(Field.manual(new SetSource(packSetCodes.get(i))), booster, null));
            }
            if (packSetCodes.size() > MAX_ROWS) {
                notes.add("Only the first " + MAX_ROWS + " packs of the block fit.");
            }
        });
    }

    /** Uses a cube for the first row, which also sets the number of packs from the cube's file. */
    public Optional<String> fillImport(String cube) {
        chaosBag = null;
        return setSource(0, new CubeSource(cube));
    }

    // ---- resolve

    /** The effective values of every row after the cascade. Pure: it changes nothing. */
    public ResolvedSetup resolve() {
        int n = rows.size();
        PackSource[] source = new PackSource[n];
        BoosterChoice[] wanted = new BoosterChoice[n];
        for (int i = 0; i < n; i++) {
            PackRow row = rows.get(i);
            source[i] = i == 0 || row.source().manual() ? row.source().value() : source[i - 1];
            if (source[i].isCube()) {
                // a cube row never changes the wanted type; it passes the one above through
                wanted[i] = i == 0 ? BoosterChoice.PLAY : wanted[i - 1];
            } else {
                wanted[i] = i == 0 || row.booster().manual() ? row.booster().value() : wanted[i - 1];
            }
        }

        int effectivePod = pod != null ? pod : defaultPod(source[0]);
        List<ResolvedRow> resolved = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            PackRow row = rows.get(i);
            boolean sourceManual = i > 0 && row.source().manual() || i == 0;
            boolean boosterManual = i > 0 && row.booster().manual() || i == 0;
            PickRule pick;
            if (row.pick() != null) {
                pick = row.pick();
            } else if (source[i] instanceof SetSource set) {
                pick = catalog.pickDefault(set.code(), effectivePod);
            } else {
                pick = PickRule.of(1);
            }
            boolean pickIsDefault = row.pick() == null;
            if (source[i] instanceof CubeSource) {
                resolved.add(new ResolvedRow(source[i], null, false, false, null, pick, pickIsDefault,
                        sourceManual, false));
            } else {
                resolved.add(resolveSetRow(((SetSource) source[i]).code(), wanted[i], pick, pickIsDefault,
                        sourceManual, boosterManual));
            }
        }

        String rankings = null;
        for (PackSource s : source) {
            if (s instanceof CubeSource cube) {
                rankings = catalog.cubeRankings(cube.name());
                break;
            }
        }
        return new ResolvedSetup(effectivePod, pod == null, Collections.unmodifiableList(resolved),
                catalog.landSetOf(source[0]), rankings, Collections.unmodifiableMap(new TreeMap<>(stock)));
    }

    private ResolvedRow resolveSetRow(String code, BoosterChoice wanted, PickRule pick, boolean pickIsDefault,
                                      boolean sourceManual, boolean boosterManual) {
        PackSource source = new SetSource(code);
        if (wanted.generic()) {
            return new ResolvedRow(source, null, true, false, null, pick, pickIsDefault, sourceManual, boosterManual);
        }
        List<String> available = catalog.boostersOf(code);
        if (available.contains(wanted.typeName())) {
            return new ResolvedRow(source, wanted.typeName(), false, false, null, pick, pickIsDefault,
                    sourceManual, boosterManual);
        }
        String use = available.contains("Play") ? "Play"
                : available.contains("Draft") ? "Draft"
                : available.isEmpty() ? null : available.get(0);
        if (use == null) {
            return new ResolvedRow(source, null, true, true,
                    code + " has no booster data; using the generic booster.", pick, pickIsDefault,
                    sourceManual, boosterManual);
        }
        return new ResolvedRow(source, use, false, true,
                code + " has no " + wanted.typeName() + " booster; using " + use + ".", pick, pickIsDefault,
                sourceManual, boosterManual);
    }

    private int defaultPod(PackSource first) {
        int recommended = first instanceof CubeSource cube
                ? catalog.cubePod(cube.name())
                : catalog.recommendedPod(((SetSource) first).code());
        return Math.max(MIN_POD, Math.min(MAX_POD, recommended));
    }

    // ---- internals

    /** Runs an edit, then keeps the stock map in step with the rows and reports a changed default pod. */
    private Optional<String> edit(Runnable change) {
        ResolvedSetup before = resolve();
        notes = new ArrayList<>();
        change.run();
        syncStock();
        ResolvedSetup after = resolve();
        if (pod == null && before.pod() != after.pod()) {
            notes.add("Players is now " + after.pod() + ", the recommended size for the first pack.");
        }
        return notes.isEmpty() ? Optional.empty() : Optional.of(String.join(" ", notes));
    }

    private PackRow copyOfLast() {
        PackRow last = rows.get(rows.size() - 1);
        return new PackRow(Field.auto(last.source().value()), Field.auto(last.booster().value()), null);
    }

    private void redrawAll() {
        for (int i = 0; i < rows.size(); i++) {
            rows.set(i, rows.get(i).withSource(Field.manual(new SetSource(chaosBag.getNextItem()))));
        }
    }

    private void applyCubePackCount(String cube) {
        int wanted = Math.min(catalog.cubeNumPacks(cube), MAX_ROWS);
        if (wanted < 1) {
            return;
        }
        while (rows.size() < wanted) {
            rows.add(copyOfLast());
        }
        List<Integer> handSet = new ArrayList<>();
        int removed = rows.size() - wanted;
        for (int i = rows.size() - 1; i >= wanted; i--) {
            if (rows.get(i).hasHandSetField()) {
                handSet.add(i + 1);
            }
            rows.remove(i);
        }
        if (removed > 0) {
            Collections.reverse(handSet);
            String note = removed + (removed == 1 ? " pack was" : " packs were") + " removed to match the cube's "
                    + wanted + " packs.";
            if (!handSet.isEmpty()) {
                note += " Hand-set values were lost on row " + handSet + ".";
            }
            notes.add(note);
        }
    }

    private void syncStock() {
        ResolvedSetup resolved = resolveSourcesOnly();
        Map<String, StockMode> next = new TreeMap<>();
        for (String cube : resolved.stock().keySet()) {
            next.put(cube, stock.containsKey(cube) ? stock.get(cube)
                    : catalog.cubeSingleton(cube) ? StockMode.EACH_CARD_ONCE : StockMode.EVERY_LISTED_COPY);
        }
        stock.clear();
        stock.putAll(next);
    }

    /** A resolve that only lists the cubes in use, so it can run between an edit and the stock update. */
    private ResolvedSetup resolveSourcesOnly() {
        Map<String, StockMode> cubes = new TreeMap<>();
        PackSource previous = null;
        for (int i = 0; i < rows.size(); i++) {
            PackRow row = rows.get(i);
            PackSource source = i == 0 || row.source().manual() ? row.source().value() : previous;
            previous = source;
            if (source instanceof CubeSource cube) {
                cubes.put(cube.name(), StockMode.EACH_CARD_ONCE);
            }
        }
        return new ResolvedSetup(0, true, List.of(), null, null, cubes);
    }
}
