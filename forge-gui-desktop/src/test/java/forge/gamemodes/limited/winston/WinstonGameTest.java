package forge.gamemodes.limited.winston;

import forge.gamemodes.limited.setup.PlannedDraft;
import forge.item.PaperCard;
import forge.net.TestUtils;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertTrue;

public class WinstonGameTest {
    @BeforeClass
    public void init() {
        TestUtils.ensureFModelInitialized();
    }

    @DataProvider(name = "pods")
    public Object[][] pods() {
        return new Object[][] {{2}, {4}, {8}};
    }

    private interface Policy {
        boolean take(WinstonGame game);
    }

    /** Plays to the end with a policy; returns the number of steps. */
    private static int play(WinstonGame game, Policy policy, int limit) {
        game.start();
        int steps = 0;
        while (!game.isFinished() && steps < limit) {
            if (policy.take(game)) {
                game.take();
            } else {
                game.pass();
            }
            steps++;
        }
        return steps;
    }

    private static void assertConserved(WinstonGame game, int total) {
        int count = game.deckSize();
        for (int i = 0; i < game.pileSizes().size(); i++) {
            count += game.pileSize(i);
        }
        for (int s = 0; s < game.seats(); s++) {
            count += game.poolOf(s).size();
        }
        assertEquals(count, total);
    }

    @Test(dataProvider = "pods")
    public void startWithOneCardOnEachPile(int pod) {
        PlannedDraft plan = WinstonTestSupport.plan(pod, 1);
        WinstonGame game = WinstonGame.fromPlan(plan, 5);
        assertEquals(game.pileSizes(), List.of(1, 1, 1));
        assertTrue(game.deckSize() > 3);
    }

    @Test
    public void shuffleAllPacksTogetherAndDropBasics() {
        PlannedDraft plan = WinstonTestSupport.plan(2, 1);
        int packCards = 0;
        for (var round : plan.rounds()) {
            for (List<PaperCard> pack : round.peekPacks()) {
                packCards += pack.size();
            }
        }
        WinstonGame game = WinstonGame.fromPlan(plan, 5);
        assertEquals(game.deckSize() + 3 + game.basicsDropped(), packCards);
    }

    @Test(dataProvider = "pods")
    public void passTheTakingTurnsClockwiseFromARandomSeat(int pod) {
        WinstonGame game = WinstonGame.fromPlan(WinstonTestSupport.plan(pod, 2), 9);
        game.start();
        int first = game.currentSeat();
        game.take();
        assertEquals(game.currentSeat(), (first + 1) % pod);
    }

    @Test
    public void addOneDeckCardToAPassedPileAndTheTopCardToAnAllPassTurn() {
        WinstonGame game = WinstonGame.fromPlan(WinstonTestSupport.plan(2, 3), 11);
        game.start();
        int seat = game.currentSeat();
        int deck = game.deckSize();
        game.pass();
        assertEquals(game.pileSize(0), 2);
        assertEquals(game.deckSize(), deck - 1);
        game.pass();
        game.pass();
        // a card went onto each of the three piles and one more went to the seat blind
        assertEquals(game.deckSize(), deck - 4);
        assertEquals(game.poolOf(seat).size(), 1);
        assertTrue(game.currentSeat() != seat);
    }

    @Test
    public void refillATakenPileFromTheDeck() {
        WinstonGame game = WinstonGame.fromPlan(WinstonTestSupport.plan(2, 3), 11);
        game.start();
        int seat = game.currentSeat();
        int deck = game.deckSize();
        game.pass(); // pile 1 grows to 2 cards
        game.take(); // the seat takes pile 2, which holds 1 card, and a deck card replaces it
        assertEquals(game.poolOf(seat).size(), 1);
        assertEquals(game.pileSize(1), 1);
        assertEquals(game.deckSize(), deck - 2);
    }

    @Test(dataProvider = "pods")
    public void keepEveryCardInExactlyOnePlace(int pod) {
        PlannedDraft plan = WinstonTestSupport.plan(pod, 4);
        WinstonGame game = WinstonGame.fromPlan(plan, 13);
        int total = game.deckSize() + 3;
        Random random = new Random(1);
        game.start();
        while (!game.isFinished()) {
            assertConserved(game, total);
            if (random.nextBoolean()) {
                game.take();
            } else {
                game.pass();
            }
        }
        assertConserved(game, total);
        Set<PaperCard> seen = new HashSet<>();
        int cards = 0;
        for (int s = 0; s < pod; s++) {
            cards += game.poolOf(s).size();
            seen.addAll(game.poolOf(s));
        }
        assertEquals(cards, total);
        assertTrue(seen.size() > 0);
    }

    @Test(dataProvider = "pods")
    public void finishWhenEveryoneAlwaysPasses(int pod) {
        WinstonGame game = WinstonGame.fromPlan(WinstonTestSupport.plan(pod, 5), 17);
        play(game, g -> false, 100_000);
        assertTrue(game.isFinished(), "an always-pass draft must end");
        assertEquals(game.deckSize(), 0);
    }

    @Test(dataProvider = "pods")
    public void finishWhenEveryoneAlwaysTakes(int pod) {
        WinstonGame game = WinstonGame.fromPlan(WinstonTestSupport.plan(pod, 6), 19);
        play(game, g -> true, 100_000);
        assertTrue(game.isFinished());
    }

    @Test
    public void giveTheSameDraftForTheSameSeed() {
        PlannedDraft plan = WinstonTestSupport.plan(4, 7);
        List<List<PaperCard>> pools = new ArrayList<>();
        for (int run = 0; run < 2; run++) {
            WinstonGame game = WinstonGame.fromPlan(plan, 23);
            Random random = new Random(3);
            game.start();
            while (!game.isFinished()) {
                if (random.nextInt(3) == 0) {
                    game.take();
                } else {
                    game.pass();
                }
            }
            pools.add(new ArrayList<>(game.poolOf(0)));
        }
        assertEquals(pools.get(0), pools.get(1));
    }
}
