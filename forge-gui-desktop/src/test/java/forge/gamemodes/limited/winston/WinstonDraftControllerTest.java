package forge.gamemodes.limited.winston;

import forge.deck.Deck;
import forge.deck.DeckGroup;
import forge.deck.DeckSection;
import forge.gamemodes.limited.winston.WinstonDraftView.PileInfo;
import forge.item.PaperCard;
import forge.net.TestUtils;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;

import java.util.ArrayList;
import java.util.List;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertNotNull;
import static org.testng.Assert.assertNull;
import static org.testng.Assert.assertTrue;

public class WinstonDraftControllerTest {
    @BeforeClass
    public void init() {
        TestUtils.ensureFModelInitialized();
    }

    private static final class FakeView implements WinstonDraftView {
        List<PileInfo> piles = List.of();
        int deck;
        boolean actions;
        boolean finished;
        final List<String> log = new ArrayList<>();
        List<PaperCard> pool = List.of();

        @Override public void showPiles(List<PileInfo> p) { piles = p; }
        @Override public void showDeck(int d) { deck = d; }
        @Override public void showStatus(String s) { }
        @Override public void showLogLine(String line) { log.add(line); }
        @Override public void showPool(List<PaperCard> p) { pool = p; }
        @Override public void setActionsEnabled(boolean e) { actions = e; }
        @Override public void showFinished() { finished = true; }
    }

    private FakeView view;
    private WinstonDraftController controller;
    private WinstonRunner runner;
    private WinstonGame game;

    private void setUp(int pod, PileChooser ai) {
        view = new FakeView();
        game = WinstonGame.fromPlan(WinstonTestSupport.plan(pod, 3), 41);
        controller = new WinstonDraftController(view, game, Runnable::run,
                (key, args) -> key + java.util.Arrays.toString(args), null);
        PileChooser[] choosers = new PileChooser[pod];
        PickTracker[] trackers = new PickTracker[pod];
        for (int i = 0; i < pod; i++) {
            choosers[i] = ai;
            trackers[i] = new PickTracker(c -> 50);
        }
        runner = new WinstonRunner(game, choosers, trackers, controller, Runnable::run, 0);
        controller.attach(runner);
        runner.start();
    }

    @Test
    public void showFullCardsOnlyForTheHumansPile() {
        setUp(2, (v, p, t) -> false);
        assertTrue(view.actions);
        int shown = 0;
        for (PileInfo pile : view.piles) {
            if (pile.evaluated()) {
                shown++;
                assertNotNull(pile.cards());
            } else {
                assertNull(pile.cards());
            }
        }
        assertEquals(shown, 1);
    }

    @Test
    public void trackPileSizesAndTheDeckAcrossTurns() {
        setUp(2, (v, p, t) -> false);
        controller.onPass();
        // the human passed pile 1, then the AI passed all three piles and took a blind card
        int sum = view.deck;
        for (PileInfo pile : view.piles) {
            sum += pile.size();
        }
        sum += game.poolOf(0).size() + game.poolOf(1).size();
        int total = game.deckSize();
        for (int i = 0; i < 3; i++) {
            total += game.pileSize(i);
        }
        total += game.poolOf(0).size() + game.poolOf(1).size();
        assertEquals(sum, total);
        assertEquals(view.deck, game.deckSize());
    }

    @Test
    public void logEveryAiTurnWithoutNamingCards() {
        setUp(2, (v, p, t) -> true);
        controller.onTake();
        assertFalse(view.log.isEmpty());
        for (String line : view.log) {
            assertFalse(line.contains("Lightning"), line);
        }
        assertTrue(view.log.stream().anyMatch(l -> l.startsWith("lblWinstonOppTook")));
    }

    @Test
    public void disableActionsOnAnAiTurnAndFinishTheDraft() {
        setUp(2, (v, p, t) -> true);
        int guard = 0;
        while (!controller.isFinished() && guard++ < 10_000) {
            assertTrue(view.actions);
            controller.onTake();
        }
        assertTrue(controller.isFinished());
        assertTrue(view.finished);
        assertFalse(view.actions);
        assertEquals(controller.pool().size(), game.poolOf(0).size());
    }

    @Test
    public void saveAGroupWithOneAiDeckForEveryOtherSeat() {
        setUp(4, (v, p, t) -> false);
        int guard = 0;
        while (!controller.isFinished() && guard++ < 100_000) {
            controller.onPass();
        }
        assertTrue(controller.isFinished());
        Deck human = controller.humanDeck("mine");
        assertEquals(human.get(DeckSection.Sideboard).countAll(), controller.pool().size());
        DeckGroup group = controller.finishedGroup("mine", human);
        assertEquals(group.getAiDecks().size(), 3);
        assertEquals(group.getHumanDeck().getName(), "mine");
    }
}
