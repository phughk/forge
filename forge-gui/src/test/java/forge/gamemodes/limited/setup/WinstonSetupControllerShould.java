package forge.gamemodes.limited.setup;

import forge.gamemodes.limited.setup.DraftSetupView.StartState;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

/** The Winston click path with a fake view: no window, no card database. */
public class WinstonSetupControllerShould {
    private static final PlannedDraft PLAN = new PlannedDraft(2, List.of(), List.of(), null, null, "test", 1, List.of());

    private static final class FakeView implements DraftSetupView {
        final List<StartState> states = new ArrayList<>();
        Boolean picksVisible;
        int pod;
        @Override public void showRows(List<ResolvedRow> r, List<List<String>> options) { }
        @Override public void showPod(int p, boolean manual) { pod = p; }
        @Override public void showTotals(int packs, List<Estimate> estimates) { }
        @Override public void showNote(String note) { }
        @Override public void showProblems(List<Problem> p) { }
        @Override public void showState(StartState state) { states.add(state); }
        @Override public void setEditable(boolean e) { }
        @Override public void setChoices(List<String> sets, List<String> cubes, List<String> blocks) { }
        @Override public void setPicksVisible(boolean visible) { picksVisible = visible; }
    }

    private static final class RecordingPlanner extends PackPlanner {
        final List<Boolean> lapFlags = new ArrayList<>();
        PlanResult next = new PlanResult(List.of(), PLAN);

        @Override
        public PlanResult plan(ResolvedSetup setup, long seed, boolean warnAboutLaps) {
            lapFlags.add(warnAboutLaps);
            return next;
        }
    }

    private FakeView view;
    private RecordingPlanner planner;
    private List<PlannedDraft> started;
    private WinstonSetupController controller;

    @BeforeMethod
    public void setUp() {
        view = new FakeView();
        planner = new RecordingPlanner();
        started = new ArrayList<>();
        controller = new WinstonSetupController(view, new FakeSetCatalog(), planner, Runnable::run, Runnable::run,
                Date::new, () -> 7L, plan -> started.add(plan));
    }

    @Test
    public void hidePicksAndShowTwoPlayers() {
        assertEquals(view.picksVisible, Boolean.FALSE);
        assertEquals(view.pod, 2);
    }

    @Test
    public void planWithoutTheLapWarningAndStart() {
        controller.onStart();
        assertEquals(planner.lapFlags, List.of(false));
        assertEquals(started, List.of(PLAN));
        assertEquals(view.states.get(view.states.size() - 2), StartState.STARTED);
    }

    @Test
    public void takeThePodTheUserChose() {
        controller.onPodChosen(5);
        assertEquals(view.pod, 5);
        assertEquals(controller.setup().pod(), 5);
    }

    @Test
    public void notStartWhenThePlanHasErrors() {
        planner.next = new PlanResult(List.of(new Problem(0, "", 0, 0, false, "bad")), null);
        controller.onStart();
        assertTrue(started.isEmpty());
        assertEquals(view.states.get(view.states.size() - 1), StartState.PROBLEMS);
        assertFalse(view.states.contains(StartState.STARTED));
    }
}
