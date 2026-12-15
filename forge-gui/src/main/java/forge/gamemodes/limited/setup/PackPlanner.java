package forge.gamemodes.limited.setup;

import forge.StaticData;
import forge.card.CardEdition;
import forge.card.PickRule;
import forge.card.PrintSheet;
import forge.gamemodes.limited.BoosterDraft;
import forge.gamemodes.limited.CustomLimited;
import forge.gamemodes.limited.setup.PackSource.CubeSource;
import forge.gamemodes.limited.setup.PackSource.SetSource;
import forge.item.PaperCard;
import forge.item.SealedTemplate;
import forge.item.generation.BoosterGenerator;
import forge.item.generation.UnOpenedProduct;
import org.apache.commons.lang3.tuple.Pair;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.Function;

/**
 * Validates a {@link ResolvedSetup} and builds all of its packs. Every random choice comes from one
 * {@link Random} made from the seed, so the same seed gives the same packs.
 */
public class PackPlanner {

    /** A cube as the planner reads it: its own layout and its cards. */
    private record CubeData(CustomLimited cube, List<Pair<String, Integer>> slots, List<PaperCard> cards) { }

    private final Function<String, CustomLimited> cubeLookup;

    public PackPlanner() {
        this(PackPlanner::findShippedCube);
    }

    /** @param cubeLookup finds a cube by name, or returns null; tests pass their own cubes */
    public PackPlanner(Function<String, CustomLimited> cubeLookup) {
        this.cubeLookup = cubeLookup;
    }

    public PlanResult plan(ResolvedSetup setup, long seed) {
        return plan(setup, seed, true);
    }

    /** @param warnAboutLaps false when packs are not passed around, as in Winston */
    public PlanResult plan(ResolvedSetup setup, long seed, boolean warnAboutLaps) {
        Random random = new Random(seed);
        List<ResolvedRow> rows = setup.rows();
        int pod = setup.pod();
        List<Problem> problems = new ArrayList<>();

        SealedTemplate[] templates = new SealedTemplate[rows.size()];
        Map<String, CubeData> cubes = new LinkedHashMap<>();
        Map<String, List<Integer>> cubeRows = new LinkedHashMap<>();
        for (int i = 0; i < rows.size(); i++) {
            ResolvedRow row = rows.get(i);
            if (row.source() instanceof SetSource set) {
                templates[i] = templateOf(set.code(), row);
                if (templates[i] == null) {
                    problems.add(new Problem(i, "", 0, 0, false,
                            set.code() + " has no booster to build packs from. Choose another set."));
                } else {
                    checkSlots(i, templates[i], problems);
                }
            } else {
                String name = ((CubeSource) row.source()).name();
                CubeData data = cubes.get(name);
                if (data == null) {
                    data = readCube(name);
                    if (data != null) {
                        cubes.put(name, data);
                    }
                }
                if (data == null) {
                    problems.add(new Problem(i, "", 0, 0, false, "The cube " + name + " was not found."));
                } else {
                    cubeRows.computeIfAbsent(name, k -> new ArrayList<>()).add(i);
                }
            }
        }
        for (Map.Entry<String, List<Integer>> entry : cubeRows.entrySet()) {
            checkCube(entry.getKey(), cubes.get(entry.getKey()), entry.getValue(), pod, setup, problems);
        }
        for (int i = 0; warnAboutLaps && i < rows.size(); i++) {
            warnAboutPackSize(i, rows.get(i), templates[i], cubes, pod, problems);
        }

        boolean errors = false;
        for (Problem problem : problems) {
            errors |= !problem.warning();
        }
        if (errors) {
            return new PlanResult(Collections.unmodifiableList(problems), null);
        }

        Map<Integer, List<List<PaperCard>>> cubePacks = new LinkedHashMap<>();
        for (Map.Entry<String, List<Integer>> entry : cubeRows.entrySet()) {
            StockMode mode = setup.stock().getOrDefault(entry.getKey(), StockMode.EACH_CARD_ONCE);
            CubeData data = cubes.get(entry.getKey());
            if (mode == StockMode.EACH_CARD_ONCE) {
                List<Problem> drawProblems = new ArrayList<>();
                cubePacks.putAll(drawWithoutReplacement(data, entry.getValue(), pod, random, drawProblems));
                if (!drawProblems.isEmpty()) {
                    problems.addAll(drawProblems);
                    return new PlanResult(Collections.unmodifiableList(problems), null);
                }
            } else {
                for (int rowIndex : entry.getValue()) {
                    UnOpenedProduct product = new UnOpenedProduct(data.cube().getSealedProductTemplate(),
                            data.cube().getCardPool());
                    List<List<PaperCard>> packs = new ArrayList<>();
                    for (int seat = 0; seat < pod; seat++) {
                        packs.add(product.get(random));
                    }
                    cubePacks.put(rowIndex, packs);
                }
            }
        }

        List<PrebuiltRound> rounds = new ArrayList<>();
        List<PickRule> pickRules = new ArrayList<>();
        for (int i = 0; i < rows.size(); i++) {
            List<List<PaperCard>> packs = cubePacks.get(i);
            if (packs == null) {
                packs = new ArrayList<>();
                for (int seat = 0; seat < pod; seat++) {
                    packs.add(BoosterGenerator.getBoosterPack(templates[i], random));
                }
            }
            rounds.add(new PrebuiltRound(packs));
            pickRules.add(rows.get(i).pick());
        }

        String landSet = setup.landSet();
        if (landSet == null) {
            CardEdition any = CardEdition.Predicates.getRandomSetWithAllBasicLands(StaticData.instance().getEditions());
            landSet = any == null ? null : any.getCode();
        }
        return new PlanResult(Collections.unmodifiableList(problems),
                new PlannedDraft(pod, rounds, pickRules, landSet, setup.rankingsFile(), productName(rows), seed,
                        logLines(setup, seed)));
    }

    // ---- reading

    private static SealedTemplate templateOf(String code, ResolvedRow row) {
        if (row.generic()) {
            return SealedTemplate.genericDraftBooster;
        }
        CardEdition edition = StaticData.instance().getEditions().get(code);
        return edition == null ? null : edition.getBoosterTemplate(row.boosterName());
    }

    /** Finds a cube of the draft folder by name, or returns null. */
    public CustomLimited shippedCube(String name) {
        return findShippedCube(name);
    }

    private static CustomLimited findShippedCube(String name) {
        for (CustomLimited cube : BoosterDraft.getCubes()) {
            if (cube.getName().equalsIgnoreCase(name)) {
                return cube;
            }
        }
        return null;
    }

    private CubeData readCube(String name) {
        CustomLimited cube = cubeLookup.apply(name);
        return cube == null ? null
                : new CubeData(cube, cube.getSealedProductTemplate().getSlots(), cube.getCardPool().toFlatList());
    }

    private static List<PaperCard> distinctCards(PrintSheet sheet) {
        return new ArrayList<>(new LinkedHashSet<>(sheet.toFlatList()));
    }

    // ---- checks

    /** A set slot must have at least as many distinct cards as it needs per pack. */
    private static void checkSlots(int row, SealedTemplate template, List<Problem> problems) {
        for (Pair<String, Integer> slot : template.getSlots()) {
            PrintSheet sheet;
            try {
                sheet = BoosterGenerator.slotSheet(template, slot.getLeft());
            } catch (RuntimeException e) {
                problems.add(new Problem(row, slot.getLeft(), slot.getRight(), 0, false,
                        "The slot has no card sheet. Choose another booster type."));
                continue;
            }
            if (sheet == null) {
                continue;
            }
            int distinct = new HashSet<>(sheet.toFlatList()).size();
            if (distinct < slot.getRight()) {
                problems.add(new Problem(row, slot.getLeft(), slot.getRight(), distinct, false,
                        "The set has too few cards for this slot. Choose another booster type or set."));
            }
        }
    }

    private static void checkCube(String name, CubeData data, List<Integer> cubeRows, int pod, ResolvedSetup setup,
                                  List<Problem> problems) {
        int first = cubeRows.get(0);
        int packs = cubeRows.size() * pod;
        StockMode mode = setup.stock().getOrDefault(name, StockMode.EACH_CARD_ONCE);
        int total = 0;
        for (Pair<String, Integer> slot : data.slots()) {
            int distinct = distinctCards(BoosterGenerator.makeSheet(slot.getLeft(), data.cards())).size();
            int perPack = slot.getRight();
            total += perPack * packs;
            if (distinct < perPack) {
                problems.add(new Problem(first, slot.getLeft(), perPack, distinct, false,
                        "The cube has too few cards for this slot in one pack."));
            } else if (mode == StockMode.EACH_CARD_ONCE && perPack * packs > distinct) {
                problems.add(new Problem(first, slot.getLeft(), perPack * packs, distinct, false,
                        "Use fewer packs, a smaller pod, or the \"every listed copy\" setting."));
            }
        }
        if (mode == StockMode.EACH_CARD_ONCE) {
            int pool = new HashSet<>(data.cards()).size();
            if (total > pool) {
                problems.add(new Problem(first, "cube", total, pool, false,
                        "Use fewer packs, a smaller pod, or the \"every listed copy\" setting."));
            }
        }
    }

    private static void warnAboutPackSize(int row, ResolvedRow resolved, SealedTemplate template,
                                          Map<String, CubeData> cubes, int pod, List<Problem> problems) {
        int size;
        if (template != null) {
            size = template.getNumberOfCardsExpected();
        } else if (resolved.source() instanceof CubeSource cube && cubes.get(cube.name()) != null) {
            size = 0;
            for (Pair<String, Integer> slot : cubes.get(cube.name()).slots()) {
                size += slot.getRight();
            }
        } else {
            return;
        }
        PickRule rule = resolved.pick();
        int later = rule.picksForPass(1);
        int perLap = later * pod + (rule.picksForPass(0) - later);
        if (perLap > size) {
            problems.add(new Problem(row, "", perLap, size, true,
                    "One lap of picks takes more cards than a pack holds. Use fewer picks or fewer players."));
        }
    }

    // ---- drawing

    /**
     * Shared pool, no card in two packs: slots with the fewest eligible cards are filled first, so a
     * narrow slot (rares) is not starved by a wide one (any).
     */
    private static Map<Integer, List<List<PaperCard>>> drawWithoutReplacement(CubeData data, List<Integer> rowIndexes,
                                                                              int pod, Random random,
                                                                              List<Problem> problems) {
        List<Pair<String, Integer>> slots = data.slots();
        int packCount = rowIndexes.size() * pod;
        List<List<List<PaperCard>>> bySlot = new ArrayList<>();
        List<List<PaperCard>> eligible = new ArrayList<>();
        for (Pair<String, Integer> slot : slots) {
            eligible.add(distinctCards(BoosterGenerator.makeSheet(slot.getLeft(), data.cards())));
            List<List<PaperCard>> perPack = new ArrayList<>();
            for (int p = 0; p < packCount; p++) {
                perPack.add(new ArrayList<>());
            }
            bySlot.add(perPack);
        }
        List<Integer> order = new ArrayList<>();
        for (int s = 0; s < slots.size(); s++) {
            order.add(s);
        }
        order.sort((a, b) -> Integer.compare(eligible.get(a).size(), eligible.get(b).size()));

        Set<PaperCard> used = new HashSet<>();
        for (int s : order) {
            List<PaperCard> candidates = new ArrayList<>(eligible.get(s));
            Collections.shuffle(candidates, random);
            int next = 0;
            for (int p = 0; p < packCount; p++) {
                List<PaperCard> pack = bySlot.get(s).get(p);
                while (pack.size() < slots.get(s).getRight() && next < candidates.size()) {
                    PaperCard card = candidates.get(next++);
                    if (used.add(card)) {
                        pack.add(card);
                    }
                }
                if (pack.size() < slots.get(s).getRight()) {
                    problems.add(new Problem(rowIndexes.get(p / pod), slots.get(s).getLeft(),
                            slots.get(s).getRight() * packCount, eligible.get(s).size(), false,
                            "The cube ran out of cards for this slot. Use fewer packs or a smaller pod."));
                    return Collections.emptyMap();
                }
            }
        }

        Map<Integer, List<List<PaperCard>>> result = new LinkedHashMap<>();
        for (int r = 0; r < rowIndexes.size(); r++) {
            List<List<PaperCard>> packs = new ArrayList<>();
            for (int seat = 0; seat < pod; seat++) {
                List<PaperCard> pack = new ArrayList<>();
                for (int s = 0; s < slots.size(); s++) {
                    pack.addAll(bySlot.get(s).get(r * pod + seat));
                }
                packs.add(pack);
            }
            result.put(rowIndexes.get(r), packs);
        }
        return result;
    }

    // ---- naming and log

    private static String describe(PackSource source) {
        return source instanceof SetSource set ? set.code() : ((CubeSource) source).name();
    }

    private static String productName(List<ResolvedRow> rows) {
        String first = describe(rows.get(0).source());
        for (ResolvedRow row : rows) {
            if (!describe(row.source()).equals(first)) {
                return "Custom draft";
            }
        }
        return first + " x" + rows.size();
    }

    private static List<String> logLines(ResolvedSetup setup, long seed) {
        List<String> lines = new ArrayList<>();
        for (int i = 0; i < setup.rows().size(); i++) {
            ResolvedRow row = setup.rows().get(i);
            String booster = row.source().isCube() ? "cube layout"
                    : row.generic() ? "generic" : row.boosterName();
            String stock = row.source() instanceof CubeSource cube
                    ? ", stock " + setup.stock().get(cube.name()) : "";
            lines.add("Round " + (i + 1) + ": " + describe(row.source()) + ", booster " + booster
                    + (row.boosterFellBack() ? " (fallback)" : "") + ", picks " + row.pick()
                    + (row.pickIsDefault() ? " (default)" : " (set by hand)")
                    + ", source " + (row.sourceManual() ? "by hand" : "follows above")
                    + stock + ", players " + setup.pod() + ", seed " + seed);
        }
        return lines;
    }
}
