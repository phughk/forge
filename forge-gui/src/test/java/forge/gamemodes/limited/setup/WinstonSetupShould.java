package forge.gamemodes.limited.setup;

import forge.gamemodes.limited.setup.PackSource.SetSource;
import org.testng.annotations.Test;

import java.util.Date;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertThrows;
import static org.testng.Assert.assertTrue;

public class WinstonSetupShould {
    private static WinstonSetup fresh() {
        return WinstonSetup.createDefault(new FakeSetCatalog(), new Date());
    }

    @Test
    public void defaultToTwoPlayersAndThreeRows() {
        WinstonSetup setup = fresh();
        assertEquals(setup.pod(), 2);
        assertEquals(setup.rows().size(), 3);
    }

    @Test
    public void keepTheTwoPlayersWhateverTheSetRecommends() {
        WinstonSetup setup = fresh();
        setup.setSource(0, new SetSource("SPD")); // SPD recommends 4 players to a booster draft
        assertEquals(setup.resolve(new FakeSetCatalog()).pod(), 2);
    }

    @Test
    public void resolveEveryRowToOnePick() {
        WinstonSetup setup = fresh();
        setup.setSource(0, new SetSource("SPD"));
        for (ResolvedRow row : setup.resolve(new FakeSetCatalog()).rows()) {
            assertEquals(row.pick().picksForPass(0), 1);
        }
    }

    @Test
    public void rejectAPodOutsideTwoToEight() {
        WinstonSetup setup = fresh();
        assertThrows(IllegalArgumentException.class, () -> setup.setPod(1));
        assertThrows(IllegalArgumentException.class, () -> setup.setPod(9));
        setup.setPod(8);
        assertEquals(setup.pod(), 8);
        assertFalse(setup.resolve(new FakeSetCatalog()).podIsDefault());
        assertTrue(setup.addRow().isEmpty());
    }
}
