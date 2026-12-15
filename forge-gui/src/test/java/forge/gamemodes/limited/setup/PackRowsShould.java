package forge.gamemodes.limited.setup;

import forge.gamemodes.limited.setup.PackSource.SetSource;
import org.testng.annotations.Test;

import java.util.Date;
import java.util.List;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertTrue;

public class PackRowsShould {
    private static PackRows fresh() {
        return PackRows.createDefault(new FakeSetCatalog(), new Date());
    }

    @Test
    public void startWithThreeRowsOfTheNewestSet() {
        PackRows rows = fresh();
        assertEquals(rows.rows().size(), PackRows.DEFAULT_ROWS);
        assertEquals(rows.firstSource(), new SetSource("BBB"));
    }

    @Test
    public void capTheRowCount() {
        PackRows rows = fresh();
        for (int i = rows.rows().size(); i < PackRows.MAX_ROWS; i++) {
            assertTrue(rows.addRow().isEmpty());
        }
        assertTrue(rows.addRow().isPresent());
        assertEquals(rows.rows().size(), PackRows.MAX_ROWS);
    }

    @Test
    public void refuseToRemoveTheFirstRow() {
        assertTrue(fresh().removeRow(0).isPresent());
    }

    @Test
    public void letRowsFollowTheRowAboveUntilSetByHand() {
        PackRows rows = fresh();
        rows.setSource(1, new SetSource("AAA"));
        assertEquals(rows.effectiveSources()[1], new SetSource("AAA"));
        assertEquals(rows.effectiveSources()[2], new SetSource("AAA"));
        rows.setSource(0, new SetSource("SPD"));
        assertEquals(rows.effectiveSources()[1], new SetSource("AAA"));
        rows.followAbove(1, PackRows.FieldKind.SOURCE);
        assertEquals(rows.effectiveSources()[1], new SetSource("SPD"));
    }

    @Test
    public void fillBlockGivesOneRowPerPack() {
        PackRows rows = fresh();
        rows.fillBlock(List.of("AAA", "BBB", "SPD", "AAA"));
        assertEquals(rows.rows().size(), 4);
        assertEquals(rows.effectiveSources()[2], new SetSource("SPD"));
    }

    @Test
    public void fallBackToAnAvailableBoosterWithANote() {
        PackRows rows = fresh();
        rows.setSource(0, new SetSource("AAA"));
        rows.setBooster(0, BoosterChoice.PLAY);
        ResolvedRow first = rows.resolveRows(2).get(0);
        assertTrue(first.boosterFellBack());
    }
}
