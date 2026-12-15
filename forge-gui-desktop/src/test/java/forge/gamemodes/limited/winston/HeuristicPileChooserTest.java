package forge.gamemodes.limited.winston;

import forge.StaticData;
import forge.card.MagicColor;
import forge.item.PaperCard;
import forge.net.TestUtils;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;

import java.util.List;
import java.util.function.ToDoubleFunction;

import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

public class HeuristicPileChooserTest {
    private PaperCard red;
    private PaperCard blue;
    private PaperCard colorless;

    @BeforeClass
    public void init() {
        TestUtils.ensureFModelInitialized();
        red = card("Lightning Bolt");
        blue = card("Counterspell");
        colorless = card("Sol Ring");
    }

    private static PaperCard card(String name) {
        return StaticData.instance().getCommonCards().getUniqueByName(name);
    }

    private static final ToDoubleFunction<PaperCard> FLAT = c -> 80;

    private PickTracker redSeat() {
        PickTracker tracker = new PickTracker(FLAT);
        for (int i = 0; i < 8; i++) {
            tracker.tookCards(List.of(red));
        }
        return tracker;
    }

    private static PileView pile(List<PaperCard> cards) {
        return new PileView(0, cards, List.of(cards.size(), 1, 1), 100);
    }

    @Test
    public void takeAPileOfOnColourStrongCards() {
        HeuristicPileChooser chooser = new HeuristicPileChooser(FLAT, 0);
        assertTrue(chooser.take(pile(List.of(red, red, colorless)), List.of(red), redSeat()));
    }

    @Test
    public void passAPileOfOffColourCardsOnceTheColoursAreSet() {
        ToDoubleFunction<PaperCard> scorer = c -> c == blue ? 55 : 80;
        HeuristicPileChooser chooser = new HeuristicPileChooser(scorer, 0);
        PickTracker tracker = new PickTracker(scorer);
        for (int i = 0; i < 10; i++) {
            tracker.tookCards(List.of(red));
        }
        assertFalse(chooser.take(pile(List.of(blue)), List.of(red), tracker));
    }

    @Test
    public void raiseTheBarInAStrongCube() {
        PickTracker weak = new PickTracker(c -> 40);
        PickTracker strong = new PickTracker(c -> 90);
        for (int i = 0; i < 20; i++) {
            weak.sawCards(List.of(red));
            strong.sawCards(List.of(red));
        }
        assertTrue(strong.bar() > weak.bar());
    }

    @Test
    public void pickTheHeaviestColours() {
        PickTracker tracker = new PickTracker(FLAT);
        tracker.tookCards(List.of(red, red, blue));
        List<Byte> colours = tracker.colors();
        assertTrue(colours.get(0) == MagicColor.RED);
        assertTrue(colours.contains(MagicColor.BLUE));
    }
}
