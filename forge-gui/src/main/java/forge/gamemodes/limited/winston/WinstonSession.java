package forge.gamemodes.limited.winston;

import forge.gamemodes.limited.CardRanker;
import forge.gamemodes.limited.IBoosterDraft;
import forge.gamemodes.limited.setup.PlannedDraft;
import forge.model.FModel;

import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Executor;
import java.util.function.BiFunction;

/**
 * One running Winston draft: the game, the AI seats, the worker thread and the controller. Both
 * screens start a draft the same way, through {@link #create}.
 */
public final class WinstonSession {
    /** How long an AI turn stays on screen. Ticket 03 makes this configurable. */
    public static final long DEFAULT_PAUSE_MILLIS = 700;

    private final WinstonRunner runner;
    private final WinstonDraftController controller;
    private final ExecutorService worker;

    private WinstonSession(WinstonRunner runner, WinstonDraftController controller, ExecutorService worker) {
        this.runner = runner;
        this.controller = controller;
        this.worker = worker;
    }

    /**
     * @param plan the validated packs and settings from the setup screen
     * @param ui runs view calls on the screen's own thread
     * @param text finds a localized message by key and arguments
     */
    public static WinstonSession create(PlannedDraft plan, WinstonDraftView view, Executor ui,
                                        BiFunction<String, Object[], String> text, long seed, long pauseMillis) {
        IBoosterDraft.LAND_SET_CODE[0] = plan.landSet() == null ? null
                : FModel.getMagicDb().getEditions().get(plan.landSet());
        IBoosterDraft.CUSTOM_RANKINGS_FILE[0] = plan.rankingsFile();

        WinstonGame game = WinstonGame.fromPlan(plan, seed);
        int seats = game.seats();
        Random random = new Random(seed ^ 0x57494E53L);
        PileChooser[] choosers = new PileChooser[seats];
        PickTracker[] trackers = new PickTracker[seats];
        for (int i = 0; i < seats; i++) {
            trackers[i] = new PickTracker(CardRanker::getRawScore);
            choosers[i] = HeuristicPileChooser.forSeat(CardRanker::getRawScore, random);
        }
        ExecutorService worker = Executors.newSingleThreadExecutor(task -> {
            Thread thread = new Thread(task, "winston-draft");
            thread.setDaemon(true);
            return thread;
        });
        WinstonDraftController controller = new WinstonDraftController(view, game, ui, text, plan.landSet());
        WinstonRunner runner = new WinstonRunner(game, choosers, trackers, controller, worker, pauseMillis);
        controller.attach(runner);
        return new WinstonSession(runner, controller, worker);
    }

    public WinstonDraftController controller() {
        return controller;
    }

    public WinstonRunner runner() {
        return runner;
    }

    /** Sends the first events. Call it once the screen is showing. */
    public void start() {
        runner.start();
    }

    /** Ends the draft and the worker thread. */
    public void close() {
        controller.onCancel();
        worker.shutdown();
    }
}
