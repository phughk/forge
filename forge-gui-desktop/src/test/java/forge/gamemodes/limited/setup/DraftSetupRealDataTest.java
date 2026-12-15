package forge.gamemodes.limited.setup;

import forge.gamemodes.limited.setup.PackSource.CubeSource;
import forge.item.PaperCard;
import forge.net.TestUtils;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

public class DraftSetupRealDataTest {
    private final StaticSetCatalog catalog = new StaticSetCatalog();

    @BeforeClass
    public void init() {
        TestUtils.ensureFModelInitialized();
    }

    private static Date date(String text) throws ParseException {
        return new SimpleDateFormat("yyyy-MM-dd").parse(text);
    }

    @Test
    public void buildTheStarTrekDefault() throws ParseException {
        DraftSetup setup = DraftSetup.createDefault(catalog, date("2026-12-14"));
        PlanResult result = new PackPlanner().plan(setup.resolve(), 42);
        assertFalse(result.hasErrors(), result.problems().toString());
        assertEquals(result.draft().rounds().size(), 3);
        int packs = 0;
        for (PrebuiltRound round : result.draft().rounds()) {
            for (List<PaperCard> pack : round.peekPacks()) {
                assertEquals(pack.size(), 14);
                packs++;
            }
        }
        assertEquals(packs, 24);
    }

    @Test
    public void buildARealCubeInBothStockModes() throws ParseException {
        for (StockMode mode : StockMode.values()) {
            DraftSetup setup = DraftSetup.createDefault(catalog, date("2026-12-14"));
            setup.setSource(0, new CubeSource("Cube Tutor 720"));
            setup.setStock("Cube Tutor 720", mode);
            PlanResult result = new PackPlanner().plan(setup.resolve(), 42);
            assertFalse(result.hasErrors(), mode + " " + result.problems());
            assertEquals(result.draft().rounds().get(0).peekPacks().get(0).size(), 15);
        }
    }

    @Test
    public void openTheTwobertCubeAsFiveRowsAtPodFour() throws ParseException {
        DraftSetup setup = DraftSetup.createDefault(catalog, date("2026-12-14"));
        setup.setSource(0, new CubeSource("The Original Recipe Twobert"));
        ResolvedSetup resolved = setup.resolve();
        assertEquals(resolved.rows().size(), 5);
        assertEquals(resolved.pod(), 4);
        PlanResult result = new PackPlanner().plan(resolved, 42);
        assertFalse(result.hasErrors(), result.problems().toString());
        assertEquals(result.draft().rounds().get(0).peekPacks().get(0).size(), 9);
    }

    /** Prints how long the biggest builds take; asserts only a generous ceiling. */
    @Test
    public void buildTheWorstCasesInReasonableTime() throws ParseException {
        for (String cube : new String[] {"Cube Tutor 720", "The Original Recipe Twobert"}) {
            for (int rows : new int[] {3, 12}) {
                DraftSetup setup = DraftSetup.createDefault(catalog, date("2026-12-14"));
                setup.setSource(0, new CubeSource(cube));
                while (setup.rows().size() < rows) {
                    setup.addRow();
                }
                while (setup.rows().size() > rows) {
                    setup.removeRow(setup.rows().size() - 1);
                }
                long start = System.nanoTime();
                PlanResult result = new PackPlanner().plan(setup.resolve(), 42);
                long millis = (System.nanoTime() - start) / 1_000_000;
                System.out.println("[TIMING] " + cube + " rows=" + rows + " pod=8 errors=" + result.hasErrors() + " " + millis + " ms");
                assertTrue(millis < 20_000, cube + " took " + millis + " ms");
            }
        }
    }
}
