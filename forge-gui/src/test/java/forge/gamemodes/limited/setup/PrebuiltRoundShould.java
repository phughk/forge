package forge.gamemodes.limited.setup;

import forge.item.PaperCard;
import org.testng.annotations.Test;

import java.util.ArrayList;
import java.util.List;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertSame;
import static org.testng.Assert.assertThrows;

public class PrebuiltRoundShould {
    @Test
    public void handOutPacksInOrderThenThrow() {
        List<PaperCard> a = new ArrayList<>();
        List<PaperCard> b = new ArrayList<>();
        PrebuiltRound round = new PrebuiltRound(List.of(a, b));
        assertSame(round.get(), a);
        assertSame(round.get(), b);
        assertThrows(IllegalStateException.class, round::get);
    }

    @Test
    public void peekWithoutConsuming() {
        List<PaperCard> a = new ArrayList<>();
        PrebuiltRound round = new PrebuiltRound(List.of(a));
        assertEquals(round.peekPacks().size(), 1);
        assertEquals(round.peekPacks().size(), 1);
        assertSame(round.get(), a);
    }
}
