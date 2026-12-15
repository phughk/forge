package forge.card;

import org.testng.annotations.Test;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertNotEquals;
import static org.testng.Assert.assertSame;
import static org.testng.Assert.assertThrows;

public class PickRuleShould {
    @Test
    public void giveNPicksOnEveryPass() {
        for (int n = 1; n <= 4; n++) {
            PickRule rule = PickRule.of(n);
            assertEquals(rule.picksForPass(0), n);
            assertEquals(rule.picksForPass(1), n);
            assertEquals(rule.picksForPass(7), n);
            assertEquals(rule.maxPerPass(), n);
        }
    }

    @Test
    public void rejectCountsOutsideOneToFour() {
        assertThrows(IllegalArgumentException.class, () -> PickRule.of(0));
        assertThrows(IllegalArgumentException.class, () -> PickRule.of(5));
    }

    @Test
    public void takeTwoThenOneForFirstPick() {
        assertEquals(PickRule.FIRST_PICK.picksForPass(0), 2);
        assertEquals(PickRule.FIRST_PICK.picksForPass(1), 1);
        assertEquals(PickRule.FIRST_PICK.picksForPass(5), 1);
        assertEquals(PickRule.FIRST_PICK.maxPerPass(), 2);
    }

    @Test
    public void convertLegacyRules() {
        DraftOptions.DoublePick never = DraftOptions.DoublePick.NEVER;
        assertEquals(PickRule.fromLegacy(never, 8), PickRule.of(1));
        assertEquals(PickRule.fromLegacy(null, 8), PickRule.of(1));
        assertEquals(PickRule.fromLegacy(DraftOptions.DoublePick.ALWAYS, 8), PickRule.of(2));
        assertEquals(PickRule.fromLegacy(DraftOptions.DoublePick.FIRST_PICK, 8), PickRule.FIRST_PICK);
        assertEquals(PickRule.fromLegacy(DraftOptions.DoublePick.WHEN_POD_SIZE_IS_4, 4), PickRule.of(2));
        assertEquals(PickRule.fromLegacy(DraftOptions.DoublePick.WHEN_POD_SIZE_IS_4, 8), PickRule.of(1));
    }

    @Test
    public void compareByTheTwoNumbers() {
        assertEquals(PickRule.of(2), PickRule.of(2));
        assertEquals(PickRule.of(2).hashCode(), PickRule.of(2).hashCode());
        assertNotEquals(PickRule.of(2), PickRule.FIRST_PICK);
        assertSame(PickRule.of(3), PickRule.of(3));
    }
}
