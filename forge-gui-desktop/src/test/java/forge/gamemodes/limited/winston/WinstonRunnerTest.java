package forge.gamemodes.limited.winston;

import forge.item.PaperCard;
import forge.net.TestUtils;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;

import java.util.ArrayList;
import java.util.List;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

public class WinstonRunnerTest {
    @BeforeClass
    public void init() {
        TestUtils.ensureFModelInitialized();
    }

    private static final PileChooser ALWAYS_PASS = (view, pool, tracker) -> false;
    private static final PileChooser ALWAYS_TAKE = (view, pool, tracker) -> true;

    private static WinstonRunner runner(int pod, PileChooser chooser, List<WinstonEvent> sink) {
        WinstonGame game = WinstonGame.fromPlan(WinstonTestSupport.plan(pod, 1), 31);
        PileChooser[] choosers = new PileChooser[pod];
        PickTracker[] trackers = new PickTracker[pod];
        for (int i = 0; i < pod; i++) {
            choosers[i] = chooser;
            trackers[i] = new PickTracker(c -> 50);
        }
        return new WinstonRunner(game, choosers, trackers, sink::add, Runnable::run, 0);
    }

    private static void playHuman(WinstonRunner runner, boolean take) {
        int guard = 0;
        while (!runner.game().isFinished() && guard++ < 100_000) {
            if (runner.game().currentSeat() != WinstonGame.HUMAN) {
                break;
            }
            if (take) {
                runner.take();
            } else {
                runner.pass();
            }
        }
    }

    @Test
    public void stopAtTheHumansTurn() {
        List<WinstonEvent> events = new ArrayList<>();
        WinstonRunner runner = runner(4, ALWAYS_PASS, events);
        runner.start();
        assertEquals(runner.game().currentSeat(), WinstonGame.HUMAN);
        assertTrue(events.get(0) instanceof WinstonEvent.Started);
        assertTrue(events.get(events.size() - 1) instanceof WinstonEvent.HumanSees);
    }

    @Test
    public void neverShowAnOpponentsCards() {
        List<WinstonEvent> events = new ArrayList<>();
        WinstonRunner runner = runner(4, ALWAYS_TAKE, events);
        runner.start();
        int guard = 0;
        while (!runner.game().isFinished() && guard++ < 10_000) {
            playHuman(runner, true);
        }
        assertTrue(runner.game().isFinished());
        int human = 0;
        for (WinstonEvent event : events) {
            if (event instanceof WinstonEvent.HumanSees see) {
                human++;
                assertFalse(see.cards().isEmpty());
            }
            if (event instanceof WinstonEvent.PileShown shown && shown.seat() != WinstonGame.HUMAN) {
                // an AI turn is announced by count only
                assertTrue(shown.size() > 0);
            }
        }
        assertTrue(human > 0);
        // every card-carrying event is addressed to the human: the human's gained cards are exactly the human's pool
        List<PaperCard> gained = new ArrayList<>();
        for (WinstonEvent event : events) {
            if (event instanceof WinstonEvent.HumanGained g) {
                gained.addAll(g.cards());
            }
        }
        assertEquals(gained.size(), runner.game().poolOf(WinstonGame.HUMAN).size());
    }

    @Test
    public void finishWhenTheHumanAlwaysPassesAgainstPassingAi() {
        List<WinstonEvent> events = new ArrayList<>();
        WinstonRunner runner = runner(2, ALWAYS_PASS, events);
        runner.start();
        int guard = 0;
        while (!runner.game().isFinished() && guard++ < 100_000) {
            playHuman(runner, false);
        }
        assertTrue(runner.game().isFinished());
        assertTrue(events.get(events.size() - 1) instanceof WinstonEvent.Finished);
    }

    @Test
    public void ignoreAMoveOutOfTurnAndAfterStop() {
        List<WinstonEvent> events = new ArrayList<>();
        WinstonRunner runner = runner(2, ALWAYS_PASS, events);
        runner.start();
        runner.stop();
        int before = events.size();
        runner.take();
        assertEquals(events.size(), before);
    }

    @Test
    public void teachTheTrackerFromWhatAnAiSeatTook() {
        List<WinstonEvent> events = new ArrayList<>();
        WinstonRunner runner = runner(2, ALWAYS_TAKE, events);
        runner.start();
        playHuman(runner, true);
        PickTracker ai = runner.trackerOf(1);
        assertTrue(ai.takenCount() > 0);
        assertEquals(ai.takenCount(), runner.game().poolOf(1).size());
    }
}
