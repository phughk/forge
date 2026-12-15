package forge.screens.home.sanctioned;

import forge.card.PickRule;
import forge.gamemodes.limited.setup.PackPlanner;
import forge.gamemodes.limited.setup.PackSource;
import forge.gamemodes.limited.setup.PlanResult;
import forge.gamemodes.limited.setup.PlannedDraft;
import forge.gamemodes.limited.setup.Problem;
import forge.gamemodes.limited.setup.ResolvedRow;
import forge.gamemodes.limited.setup.ResolvedSetup;
import forge.gamemodes.limited.setup.SetCatalog;
import forge.screens.home.sanctioned.IDraftSetupView.StartState;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.concurrent.Executor;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

/** Tests the click path with a fake view: no window, no card database. */
public class CDraftSetupPanelTest {
    private static final PlannedDraft PLAN = new PlannedDraft(8, List.of(), List.of(), null, null, "test", 1, List.of());

    private static final class FakeView implements IDraftSetupView {
        final List<StartState> states = new ArrayList<>();
        List<ResolvedRow> rows = List.of();
        List<Problem> problems = List.of();
        int pod;
        List<Estimate> lastEstimates = List.of();
        boolean editable = true;

        @Override public void showRows(List<ResolvedRow> r, List<List<String>> options) { rows = r; }
        @Override public void showPod(int p, boolean manual) { pod = p; }
        @Override public void showTotals(int packs, List<Estimate> estimates) { lastEstimates = estimates; }
        @Override public void showNote(String note) { }
        @Override public void showProblems(List<Problem> p) { problems = p; }
        @Override public void showState(StartState state) { states.add(state); }
        @Override public void setEditable(boolean e) { editable = e; }
        @Override public void setChoices(List<String> sets, List<String> cubes, List<String> blocks) { }

        StartState lastState() {
            return states.get(states.size() - 1);
        }
    }

    private static final class FakeCatalog implements SetCatalog {
        @Override public String newestBoosterSet(Date today) { return "AAA"; }
        @Override public List<String> setsWithBoosters(boolean showAll) { return List.of("AAA", "BBB"); }
        @Override public List<String> boostersOf(String code) { return List.of("Play"); }
        @Override public int recommendedPod(String code) { return 8; }
        @Override public PickRule pickDefault(String code, int pod) { return PickRule.of(1); }
        @Override public List<String> cubeNames() { return List.of(); }
        @Override public boolean cubeSingleton(String name) { return true; }
        @Override public int cubeNumPacks(String name) { return 3; }
        @Override public int cubePod(String name) { return 8; }
        @Override public String cubeRankings(String name) { return null; }
        @Override public String landSetOf(PackSource source) { return "AAA"; }
        @Override public List<String> blockPacks(String block) { return List.of("AAA", "BBB", "AAA"); }
        @Override public int cubeCardCount(String name) { return 360; }
        @Override public int cubePackSize(String name) { return 15; }
    }

    private static class FakePlanner extends PackPlanner {
        PlanResult next;
        int calls;

        @Override
        public PlanResult plan(ResolvedSetup setup, long seed) {
            calls++;
            return next;
        }
    }

    private FakeView view;
    private FakePlanner planner;
    private List<PlannedDraft> started;
    private boolean startSucceeds;
    private final List<Runnable> queued = new ArrayList<>();
    private boolean deferWorker;

    private final Executor worker = task -> {
        if (deferWorker) {
            queued.add(task);
        } else {
            task.run();
        }
    };

    private CDraftSetupPanel panel() {
        return new CDraftSetupPanel(view, new FakeCatalog(), planner, worker, Runnable::run, Date::new, () -> 7L, plan -> {
            started.add(plan);
            return startSucceeds;
        });
    }

    @BeforeMethod
    public void setUp() {
        view = new FakeView();
        planner = new FakePlanner();
        planner.next = new PlanResult(List.of(), PLAN);
        started = new ArrayList<>();
        startSucceeds = true;
        queued.clear();
        deferWorker = false;
    }

    @Test
    public void showTheDefaultSetupAndStartItWithNoEdits() {
        CDraftSetupPanel panel = panel();
        assertEquals(view.rows.size(), 3);
        assertEquals(view.pod, 8);
        panel.onStart();
        assertEquals(started, List.of(PLAN));
        assertEquals(planner.calls, 1);
    }

    @Test
    public void showTheProblemsAndNotStartForABadPlan() {
        planner.next = new PlanResult(List.of(new Problem(0, "Common", 10, 3, false, "Fix it.")), null);
        CDraftSetupPanel panel = panel();
        panel.onStart();
        assertTrue(started.isEmpty());
        assertEquals(view.problems.size(), 1);
        assertEquals(view.lastState(), StartState.PROBLEMS);
        assertTrue(view.editable);
    }

    @Test
    public void startOnTheSecondClickWhenThereIsOnlyAWarning() {
        planner.next = new PlanResult(List.of(new Problem(0, "", 17, 14, true, "Packs run out.")), PLAN);
        CDraftSetupPanel panel = panel();
        panel.onStart();
        assertTrue(started.isEmpty());
        assertEquals(view.lastState(), StartState.WARNINGS);
        panel.onStart();
        assertEquals(started, List.of(PLAN));
        assertEquals(planner.calls, 1);
    }

    @Test
    public void dropTheWarningAckAfterAnEdit() {
        planner.next = new PlanResult(List.of(new Problem(0, "", 17, 14, true, "Packs run out.")), PLAN);
        CDraftSetupPanel panel = panel();
        panel.onStart();
        panel.onPodChosen(6);
        assertEquals(view.lastState(), StartState.IDLE);
        panel.onStart();
        assertEquals(planner.calls, 2);
    }

    @Test
    public void refuseEditsAndSecondClicksWhileBuilding() {
        deferWorker = true;
        CDraftSetupPanel panel = panel();
        panel.onStart();
        assertEquals(view.lastState(), StartState.BUILDING);
        assertFalse(view.editable);
        panel.onPodChosen(4);
        panel.onAddRow();
        assertEquals(panel.setup().rows().size(), 3);
        assertEquals(view.pod, 8);
        panel.onStart();
        assertEquals(queued.size(), 1);
        deferWorker = false;
        queued.get(0).run();
        assertEquals(started.size(), 1);
        assertEquals(planner.calls, 1);
    }

    @Test
    public void keepTheSetupWhenTheDraftCannotStart() {
        startSucceeds = false;
        CDraftSetupPanel panel = panel();
        panel.onPodChosen(5);
        panel.onStart();
        assertEquals(started.size(), 1);
        assertEquals(view.lastState(), StartState.IDLE);
        assertEquals(panel.setup().pod().intValue(), 5);
    }

    @Test
    public void fillTheRowsFromABlock() {
        CDraftSetupPanel panel = panel();
        panel.onFillBlock("Any");
        assertEquals(view.rows.size(), 3);
        assertEquals(view.rows.get(1).source(), new PackSource.SetSource("BBB"));
    }

    @Test
    public void showTheStockCubeEstimate() {
        CDraftSetupPanel panel = panel();
        panel.onSourceChosen(0, new PackSource.CubeSource("Cube"));
        assertEquals(view.lastEstimates.size(), 1);
        assertEquals(view.lastEstimates.get(0).needed(), 360);
    }

    @Test
    public void startFreshAfterADraftStarts() {
        CDraftSetupPanel panel = panel();
        panel.onPodChosen(5);
        panel.onStart();
        assertEquals(view.pod, 8);
        assertEquals(view.rows.size(), 3);
    }

    @Test
    public void reportAPlannerCrashAsAProblem() {
        planner = new FakePlanner() {
            @Override
            public PlanResult plan(ResolvedSetup setup, long seed) {
                throw new IllegalStateException("boom");
            }
        };
        CDraftSetupPanel panel = panel();
        panel.onStart();
        assertTrue(started.isEmpty());
        assertEquals(view.lastState(), StartState.PROBLEMS);
        assertTrue(view.editable);
    }
}
