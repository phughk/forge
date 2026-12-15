package forge.gamemodes.limited;

import forge.net.TestUtils;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;

import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertThrows;
import static org.testng.Assert.assertTrue;

/** Records the two defects of the old Winston engine. Deleted together with that engine. */
public class WinstonLegacyDefectsTest {
    @BeforeClass
    public void init() {
        TestUtils.ensureFModelInitialized();
    }

    @Test
    public void savingAiDecksThrowsAfterAnAlwaysTakeDraft() {
        WinstonDraft draft = WinstonDraft.createDraft(LimitedPoolType.Full);
        int steps = 0;
        while (draft.hasNextChoice() && steps++ < 2000) {
            draft.nextChoice();
            draft.takeActivePile(true);
        }
        assertFalse(draft.hasNextChoice());
        assertThrows(IndexOutOfBoundsException.class, draft::getComputerDecks);
    }

    @Test
    public void anAlwaysPassDraftDoesNotFinish() {
        WinstonDraft draft = WinstonDraft.createDraft(LimitedPoolType.Full);
        int steps = 0;
        while (draft.hasNextChoice() && steps++ < 5000) {
            if (draft.nextChoice() == null) {
                break;
            }
            draft.passActivePile(false);
        }
        assertTrue(draft.hasNextChoice(), "the old engine was expected to loop");
    }
}
