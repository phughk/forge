package forge.gamemodes.limited.setup;

import forge.gamemodes.limited.setup.PackSource.CubeSource;
import forge.gamemodes.limited.setup.PackSource.SetSource;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

import java.util.Date;
import java.util.List;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertNull;
import static org.testng.Assert.assertTrue;

public class ResolveShould {
    private DraftSetup setup;

    @BeforeMethod
    public void freshSetup() {
        setup = DraftSetup.createDefault(new FakeSetCatalog(), new Date());
    }

    @Test
    public void fallBackFromAMissingTypeToPlayThenDraft() {
        setup.setSource(0, new SetSource("AAA"));
        ResolvedRow row = setup.resolve().rows().get(0);
        assertEquals(row.boosterName(), "Draft");
        assertTrue(row.boosterFellBack());
        assertTrue(row.fallbackNote().contains("Play"));

        setup.setBooster(0, BoosterChoice.of("Collector"));
        setup.setSource(0, new SetSource("SPD"));
        row = setup.resolve().rows().get(0);
        assertEquals(row.boosterName(), "Play");
        assertTrue(row.boosterFellBack());
    }

    @Test
    public void useTheGenericLayoutForASetWithoutBoosterData() {
        setup.setSource(0, new SetSource("NOB"));
        ResolvedRow row = setup.resolve().rows().get(0);
        assertTrue(row.generic());
        assertTrue(row.boosterFellBack());
        assertNull(row.boosterName());
    }

    @Test
    public void keepAnAskedForGenericWithoutANote() {
        setup.setBooster(0, BoosterChoice.GENERIC);
        ResolvedRow row = setup.resolve().rows().get(0);
        assertTrue(row.generic());
        assertFalse(row.boosterFellBack());
    }

    @Test
    public void useTheCubeLayoutForACubeRow() {
        setup.setSource(1, new CubeSource("Single"));
        ResolvedRow row = setup.resolve().rows().get(1);
        assertNull(row.boosterName());
        assertFalse(row.generic());
        assertEquals(row.pick(), forge.card.PickRule.of(1));
    }

    @Test
    public void passTheWantedTypeThroughACubeRow() {
        setup.setBooster(0, BoosterChoice.of("Collector"));
        setup.setSource(1, new CubeSource("Single"));
        setup.setSource(2, new SetSource("BBB"));
        List<ResolvedRow> rows = setup.resolve().rows();
        assertEquals(rows.get(0).boosterName(), "Collector");
        assertNull(rows.get(1).boosterName());
        assertEquals(rows.get(2).boosterName(), "Collector");
        assertEquals(rows.get(2).source(), new SetSource("BBB"));
    }

    @Test
    public void takePlayWhenEveryRowAboveIsACube() {
        setup.setBooster(0, BoosterChoice.of("Collector"));
        setup.setSource(0, new CubeSource("Single"));
        setup.setSource(2, new SetSource("BBB"));
        ResolvedRow row = setup.resolve().rows().get(2);
        assertEquals(row.boosterName(), "Play");
    }

    @Test
    public void restoreTheWantedTypeWhenACubeRowBecomesASetAgain() {
        setup.setBooster(1, BoosterChoice.of("Collector"));
        setup.setSource(1, new CubeSource("Single"));
        setup.setSource(1, new SetSource("BBB"));
        assertEquals(setup.resolve().rows().get(1).boosterName(), "Collector");
    }

    @Test
    public void clampThePodToTwoToEight() {
        setup.setPod(2);
        assertEquals(setup.resolve().pod(), 2);
        setup.setPod(8);
        assertEquals(setup.resolve().pod(), 8);
    }

    @Test
    public void takeTheLandSetFromTheFirstRow() {
        assertEquals(setup.resolve().landSet(), "BBB");
        setup.setSource(0, new CubeSource("Five"));
        assertEquals(setup.resolve().landSet(), "LND");
    }

    @Test
    public void takeRankingsOnlyFromACubeRow() {
        assertNull(setup.resolve().rankingsFile());
        setup.setSource(2, new CubeSource("Five"));
        assertEquals(setup.resolve().rankingsFile(), "five_rankings.txt");
    }
}
