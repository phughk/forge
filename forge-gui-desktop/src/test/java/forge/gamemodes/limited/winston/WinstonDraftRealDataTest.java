package forge.gamemodes.limited.winston;

import forge.deck.Deck;
import forge.deck.DeckSection;
import forge.gamemodes.limited.CardRanker;
import forge.gamemodes.limited.setup.PlannedDraft;
import forge.net.TestUtils;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

import java.util.Random;

import static org.testng.Assert.assertTrue;

/** Runs whole AI-only drafts on real cards and builds every seat's deck: the check for thin pools. */
public class WinstonDraftRealDataTest {
    @BeforeClass
    public void init() {
        TestUtils.ensureFModelInitialized();
    }

    @DataProvider(name = "pods")
    public Object[][] pods() {
        return new Object[][] {{2}, {4}, {8}};
    }

    @Test(dataProvider = "pods")
    public void buildLegalDecksForEverySeat(int pod) {
        PlannedDraft plan = WinstonTestSupport.plan(pod, 99);
        WinstonGame game = WinstonGame.fromPlan(plan, 5);
        PileChooser[] choosers = new PileChooser[pod];
        PickTracker[] trackers = new PickTracker[pod];
        Random random = new Random(8);
        for (int i = 0; i < pod; i++) {
            trackers[i] = new PickTracker(CardRanker::getRawScore);
            choosers[i] = HeuristicPileChooser.forSeat(CardRanker::getRawScore, random);
        }
        // the human seat is played by the same AI so the whole draft runs without a person
        WinstonListener none = event -> { };
        WinstonRunner runner = new WinstonRunner(game, choosers, trackers, none, Runnable::run, 0);
        runner.start();
        int guard = 0;
        while (!game.isFinished() && guard++ < 100_000) {
            PileView view = game.view();
            boolean take = choosers[0].take(view, game.poolOf(0), trackers[0]);
            if (take) {
                runner.take();
            } else {
                runner.pass();
            }
            PickTracker t = trackers[0];
            if (take) {
                t.tookCards(game.poolOf(0).subList(Math.max(0, game.poolOf(0).size() - view.cards().size()),
                        game.poolOf(0).size()));
            }
        }
        assertTrue(game.isFinished());
        StringBuilder sizes = new StringBuilder();
        for (int s = 0; s < pod; s++) {
            sizes.append(game.poolOf(s).size()).append(' ');
            Deck deck = WinstonDeckBuilder.buildDeck(game.poolOf(s), trackers[s], null);
            int main = deck.get(DeckSection.Main).countAll();
            assertTrue(main >= 40, "seat " + s + " built a deck of " + main);
        }
        System.out.println("Winston pod " + pod + " pool sizes: " + sizes);
    }
}
