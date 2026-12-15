package forge.gamemodes.limited.setup;

import forge.card.PickRule;
import forge.gamemodes.limited.setup.PackSource.CubeSource;
import forge.gamemodes.limited.setup.PackSource.SetSource;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.Set;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertNull;
import static org.testng.Assert.assertTrue;

public class DraftSetupShould {
    private DraftSetup setup;

    @BeforeMethod
    public void freshSetup() {
        setup = DraftSetup.createDefault(new FakeSetCatalog(), new Date());
    }

    private static PackSource set(String code) {
        return new SetSource(code);
    }

    @Test
    public void startWithThreeRowsOfTheNewestSet() {
        ResolvedSetup resolved = setup.resolve();
        assertEquals(resolved.rows().size(), 3);
        for (ResolvedRow row : resolved.rows()) {
            assertEquals(row.source(), set("BBB"));
            assertEquals(row.boosterName(), "Play");
            assertEquals(row.pick(), PickRule.of(1));
        }
        assertEquals(resolved.pod(), 8);
        assertTrue(resolved.podIsDefault());
    }

    @Test
    public void cascadeASourceDownTheRows() {
        setup.setSource(0, set("SPD"));
        for (ResolvedRow row : setup.resolve().rows()) {
            assertEquals(row.source(), set("SPD"));
        }
    }

    @Test
    public void keepAHandSetFieldWhenTheRowAboveChanges() {
        setup.setSource(1, set("AAA"));
        setup.setSource(0, set("SPD"));
        List<ResolvedRow> rows = setup.resolve().rows();
        assertEquals(rows.get(0).source(), set("SPD"));
        assertEquals(rows.get(1).source(), set("AAA"));
        assertEquals(rows.get(2).source(), set("AAA"));
    }

    @Test
    public void followTheRowAboveAgain() {
        setup.setSource(1, set("AAA"));
        setup.followAbove(1, DraftSetup.FieldKind.SOURCE);
        assertEquals(setup.resolve().rows().get(1).source(), set("BBB"));
    }

    @Test
    public void refuseToFollowAboveOnRowOne() {
        assertTrue(setup.followAbove(0, DraftSetup.FieldKind.SOURCE).isPresent());
    }

    @Test
    public void notRemoveRowOne() {
        assertTrue(setup.removeRow(0).isPresent());
        assertEquals(setup.rows().size(), 3);
        assertFalse(setup.removeRow(2).isPresent());
        assertEquals(setup.rows().size(), 2);
    }

    @Test
    public void neverInheritPickCount() {
        setup.setPicks(0, PickRule.of(3));
        List<ResolvedRow> rows = setup.resolve().rows();
        assertEquals(rows.get(0).pick(), PickRule.of(3));
        assertFalse(rows.get(0).pickIsDefault());
        assertEquals(rows.get(1).pick(), PickRule.of(1));
        assertTrue(rows.get(1).pickIsDefault());
    }

    @Test
    public void giveSpiderManPickTwoAtPodFour() {
        setup.setSource(0, set("SPD"));
        ResolvedSetup resolved = setup.resolve();
        assertEquals(resolved.pod(), 4);
        assertEquals(resolved.rows().get(0).pick(), PickRule.of(2));
        setup.setPod(8);
        assertEquals(setup.resolve().rows().get(0).pick(), PickRule.of(1));
    }

    @Test
    public void reportANoteWhenTheDefaultPodChanges() {
        Optional<String> note = setup.setSource(0, set("SPD"));
        assertTrue(note.isPresent());
        assertTrue(note.get().contains("4"));
    }

    @Test
    public void keepAHandSetPodAndPicksWhenTheSourceChanges() {
        setup.setPod(6);
        setup.setPicks(1, PickRule.of(2));
        Optional<String> note = setup.setSource(0, set("SPD"));
        assertFalse(note.isPresent());
        assertEquals(setup.resolve().pod(), 6);
        assertEquals(setup.resolve().rows().get(1).pick(), PickRule.of(2));
    }

    @Test
    public void rejectAPodOutsideTwoToEight() {
        try {
            setup.setPod(9);
            throw new AssertionError("expected IllegalArgumentException");
        } catch (IllegalArgumentException expected) {
            // fine
        }
    }

    @Test
    public void enterACubeWithItsFileStockMode() {
        setup.setSource(1, new CubeSource("Single"));
        assertEquals(setup.stock().get("Single"), StockMode.EACH_CARD_ONCE);
        setup.setSource(1, new CubeSource("Five"));
        assertEquals(setup.stock().get("Five"), StockMode.EVERY_LISTED_COPY);
        assertFalse(setup.stock().containsKey("Single"));
    }

    @Test
    public void dropAStockEntryWithItsLastRow() {
        setup.setSource(2, new CubeSource("Single"));
        assertTrue(setup.stock().containsKey("Single"));
        setup.removeRow(2);
        assertTrue(setup.stock().isEmpty());
    }

    @Test
    public void setTheRowCountFromTheCubeOnRowOne() {
        setup.setSource(0, new CubeSource("Five"));
        assertEquals(setup.rows().size(), 5);
        assertEquals(setup.resolve().pod(), 4);
        assertEquals(setup.resolve().rankingsFile(), "five_rankings.txt");
    }

    @Test
    public void notChangeTheRowCountForACubeOnALaterRow() {
        setup.setSource(1, new CubeSource("Five"));
        assertEquals(setup.rows().size(), 3);
    }

    @Test
    public void keepRowsAddedByHandAfterTheCubeCount() {
        setup.setSource(0, new CubeSource("Five"));
        setup.addRow();
        setup.removeRow(5);
        setup.removeRow(4);
        assertEquals(setup.rows().size(), 4);
        setup.setSource(1, set("AAA"));
        assertEquals(setup.rows().size(), 4);
    }

    @Test
    public void saySoWhenCubeCountRemovesHandSetRows() {
        setup.setPicks(2, PickRule.of(3));
        Optional<String> note = setup.setSource(0, new CubeSource("Single"));
        assertFalse(note.isPresent());
        setup.setPicks(2, PickRule.of(3));
        setup.addRow();
        setup.addRow();
        setup.setPicks(4, PickRule.of(2));
        Optional<String> removed = setup.setSource(0, new CubeSource("Single"));
        assertTrue(removed.isPresent());
        assertTrue(removed.get().contains("removed"));
    }

    @Test
    public void refuseATwelfthPlusOneRow() {
        for (int i = setup.rows().size(); i < DraftSetup.MAX_ROWS; i++) {
            assertFalse(setup.addRow().isPresent());
        }
        assertEquals(setup.rows().size(), 12);
        assertTrue(setup.addRow().isPresent());
        assertEquals(setup.rows().size(), 12);
    }

    @Test
    public void fillChaosWithEverySetBeforeARepeat() {
        for (int i = setup.rows().size(); i < 6; i++) {
            setup.addRow();
        }
        setup.fillChaos(List.of("AAA", "BBB", "SPD"), new Random(42));
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < 3; i++) {
            seen.add(((SetSource) setup.rows().get(i).source().value()).code());
        }
        assertEquals(seen.size(), 3);
        for (PackRow row : setup.rows()) {
            assertTrue(row.source().manual());
        }
        List<PackRow> before = List.copyOf(setup.rows());
        setup.rerollAll();
        Set<String> again = new HashSet<>();
        for (int i = 0; i < 3; i++) {
            again.add(((SetSource) setup.rows().get(i).source().value()).code());
        }
        assertEquals(again.size(), 3);
        assertEquals(before.size(), setup.rows().size());
    }

    @Test
    public void fillAPackPerBlockSet() {
        setup.fillBlock(List.of("AAA", "BBB", "SPD"));
        assertEquals(setup.rows().size(), 3);
        assertEquals(setup.resolve().rows().get(2).source(), set("SPD"));
    }

    @Test
    public void usePodDefaultAgain() {
        setup.setPod(5);
        assertNull(null);
        setup.usePodDefault();
        assertTrue(setup.resolve().podIsDefault());
        assertEquals(setup.resolve().pod(), 8);
    }
}
