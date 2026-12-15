package forge.gamemodes.limited.setup;

import forge.StaticData;
import forge.card.CardEdition;
import forge.card.PickRule;
import forge.gamemodes.limited.CustomLimited;
import forge.gamemodes.limited.setup.PackSource.CubeSource;
import forge.gamemodes.limited.setup.PackSource.SetSource;
import forge.item.PaperCard;
import forge.net.TestUtils;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertNotNull;
import static org.testng.Assert.assertNull;
import static org.testng.Assert.assertTrue;

public class PackPlannerTest {
    private static final long SEED = 42;
    private final StaticSetCatalog catalog = new StaticSetCatalog();

    @BeforeClass
    public void init() {
        TestUtils.ensureFModelInitialized();
    }

    private static ResolvedRow cubeRow(String name, PickRule pick) {
        return new ResolvedRow(new CubeSource(name), null, false, false, null, pick, true, true, false);
    }

    private static ResolvedSetup cubeSetup(String name, int rows, int pod, StockMode mode) {
        List<ResolvedRow> list = new ArrayList<>();
        for (int i = 0; i < rows; i++) {
            list.add(cubeRow(name, PickRule.of(1)));
        }
        return new ResolvedSetup(pod, false, list, null, null, Map.of(name, mode));
    }

    private PackPlanner planner(CustomLimited... cubes) {
        Map<String, CustomLimited> byName = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (CustomLimited cube : cubes) {
            byName.put(cube.getName(), cube);
        }
        return new PackPlanner(name -> byName.containsKey(name) ? byName.get(name) : new PackPlanner().shippedCube(name));
    }

    private ResolvedSetup setOf(String code, int pod) {
        DraftSetup setup = DraftSetup.createDefault(catalog, new Date());
        setup.setSource(0, new SetSource(code));
        while (setup.rows().size() > 1) {
            setup.removeRow(1);
        }
        setup.setPod(pod);
        return setup.resolve();
    }

    private static List<String> fixtureCodes() throws IOException {
        List<String> codes = new ArrayList<>();
        for (String line : Files.readAllLines(new File("src/test/resources/forge/card/draftable-editions.txt").toPath(), StandardCharsets.UTF_8)) {
            if (!line.isBlank()) {
                codes.add(line.trim());
            }
        }
        return codes;
    }

    private static boolean hasDuplicates(List<List<PaperCard>> packs) {
        Set<PaperCard> seen = new HashSet<>();
        for (List<PaperCard> pack : packs) {
            for (PaperCard card : pack) {
                if (!seen.add(card)) {
                    return true;
                }
            }
        }
        return false;
    }

    @Test
    public void reportShortStockCubeSlotsWithTheNumbers() {
        PlanResult result = new PackPlanner().plan(cubeSetup("Cube Tutor 360 Pauper", 4, 8, StockMode.EACH_CARD_ONCE), SEED);
        assertTrue(result.hasErrors());
        Problem problem = result.problems().get(0);
        assertEquals(problem.needed(), 480);
        assertEquals(problem.available(), 360);
        assertNull(result.draft());
    }

    @Test
    public void buildAStockCubeWithoutRepeatingACard() {
        PlanResult result = new PackPlanner().plan(cubeSetup("Cube Tutor 720", 4, 8, StockMode.EACH_CARD_ONCE), SEED);
        assertFalse(result.hasErrors(), result.problems().toString());
        List<List<PaperCard>> all = new ArrayList<>();
        for (PrebuiltRound round : result.draft().rounds()) {
            all.addAll(round.peekPacks());
        }
        assertEquals(all.size(), 32);
        assertFalse(hasDuplicates(all));
    }

    @Test
    public void passASmallCubeInEveryListedCopyModeOnly() {
        CustomLimited each = TestCubes.small(true);
        CustomLimited every = TestCubes.small(false);
        PlanResult onceResult = planner(each).plan(cubeSetup("Small", 1, 8, StockMode.EACH_CARD_ONCE), SEED);
        assertTrue(onceResult.hasErrors());
        assertEquals(onceResult.problems().get(0).needed(), 24);
        assertEquals(onceResult.problems().get(0).available(), 12);
        PlanResult everyResult = planner(every).plan(cubeSetup("Small", 1, 8, StockMode.EVERY_LISTED_COPY), SEED);
        assertFalse(everyResult.hasErrors(), everyResult.problems().toString());
        assertEquals(everyResult.draft().rounds().get(0).peekPacks().size(), 8);
    }

    @Test
    public void drawTheScarcestSlotFirstForAnOverlappingCube() {
        PlanResult result = planner(TestCubes.overlap()).plan(cubeSetup("Overlap", 1, 2, StockMode.EACH_CARD_ONCE), SEED);
        assertFalse(result.hasErrors(), result.problems().toString());
        List<List<PaperCard>> packs = result.draft().rounds().get(0).peekPacks();
        assertEquals(packs.size(), 2);
        assertFalse(hasDuplicates(packs));
        for (List<PaperCard> pack : packs) {
            assertEquals(pack.size(), 15);
        }
    }

    @Test
    public void countTwoPrintingsOfOneNameAsTwoCards() {
        PlanResult result = planner(TestCubes.twoPrintings()).plan(cubeSetup("TwoPrintings", 1, 2, StockMode.EACH_CARD_ONCE), SEED);
        assertFalse(result.hasErrors(), result.problems().toString());
    }

    @Test
    public void warnWhenAPickLapNeedsMoreCardsThanAPackHolds() {
        // 15-card cube pack, pod 8, pick-2: 16 picks in one lap.
        ResolvedSetup pickTwo = new ResolvedSetup(8, false, List.of(cubeRow("Cube Tutor 720", PickRule.of(2))), null, null,
                Map.of("Cube Tutor 720", StockMode.EACH_CARD_ONCE));
        PlanResult result = new PackPlanner().plan(pickTwo, SEED);
        assertFalse(result.hasErrors());
        assertTrue(result.hasWarnings());
        ResolvedSetup first = new ResolvedSetup(8, false, List.of(cubeRow("Cube Tutor 720", PickRule.FIRST_PICK)), null, null,
                Map.of("Cube Tutor 720", StockMode.EACH_CARD_ONCE));
        assertFalse(new PackPlanner().plan(first, SEED).hasWarnings());
    }

    @Test
    public void skipTheLapWarningWhenPacksAreNotPassed() {
        ResolvedSetup pickTwo = new ResolvedSetup(8, false, List.of(cubeRow("Cube Tutor 720", PickRule.of(2))), null, null,
                Map.of("Cube Tutor 720", StockMode.EACH_CARD_ONCE));
        assertTrue(new PackPlanner().plan(pickTwo, SEED, true).hasWarnings());
        PlanResult winston = new PackPlanner().plan(pickTwo, SEED, false);
        assertFalse(winston.hasErrors());
        assertFalse(winston.hasWarnings());
    }

    @Test
    public void reportEveryProblemTogether() {
        List<ResolvedRow> rows = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            rows.add(cubeRow("Cube Tutor 360 Pauper", PickRule.of(1)));
        }
        rows.add(cubeRow("Missing Cube", PickRule.of(1)));
        PlanResult result = new PackPlanner().plan(new ResolvedSetup(8, false, rows, null, null,
                Map.of("Cube Tutor 360 Pauper", StockMode.EACH_CARD_ONCE, "Missing Cube", StockMode.EACH_CARD_ONCE)), SEED);
        assertTrue(result.problems().size() >= 2);
    }

    @Test
    public void giveTheSamePacksForTheSameSeedForEveryDraftableEdition() throws IOException {
        List<String> failures = new ArrayList<>();
        for (String code : fixtureCodes()) {
            ResolvedSetup setup = setOf(code, 8);
            PlanResult a = new PackPlanner().plan(setup, SEED);
            if (a.hasErrors()) {
                continue; // reported by the per-slot test below
            }
            PlanResult b = new PackPlanner().plan(setup, SEED);
            if (!a.draft().rounds().get(0).peekPacks().equals(b.draft().rounds().get(0).peekPacks())) {
                failures.add(code);
            }
        }
        assertTrue(failures.isEmpty(), "Packs differ for the same seed: " + failures);
    }

    /**
     * Sets whose own data cannot fill a slot. Start is blocked for them, as decided in the design.
     * Unhinged is a silver-border set whose Common sheet has 3 cards in the card database against
     * a slot of 10, so the old path padded its packs with duplicates.
     */
    private static final Set<String> BLOCKED_BY_DATA = Set.of("UNH");

    @Test
    public void passThePerSlotCheckForEveryDraftableEdition() throws IOException {
        Set<String> blocked = new HashSet<>();
        for (String code : fixtureCodes()) {
            if (new PackPlanner().plan(setOf(code, 8), SEED).hasErrors()) {
                blocked.add(code);
            }
        }
        assertEquals(blocked, BLOCKED_BY_DATA, "Editions blocked by the per-slot check changed");
    }

    @Test
    public void buildASetRowWithItsOwnPacks() {
        PlanResult result = new PackPlanner().plan(setOf("TRK", 8), SEED);
        assertFalse(result.hasErrors(), result.problems().toString());
        assertNotNull(result.draft());
        assertEquals(result.draft().rounds().get(0).peekPacks().size(), 8);
        assertEquals(StaticData.instance().getEditions().get("TRK").getCode(), "TRK");
        CardEdition ignored = null;
        assertNull(ignored);
    }
}
