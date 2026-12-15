package forge.gamemodes.limited.winston;

import forge.item.PaperCard;

import java.util.List;
import java.util.concurrent.Executor;

/**
 * Runs a {@link WinstonGame} for the human and the AI seats and reports every event to a listener on
 * the executor's thread. AI seats play one after another until it is the human's turn; the human's
 * {@link #take()} and {@link #pass()} then continue it. Tests pass a same-thread executor.
 */
public final class WinstonRunner {
    private final WinstonGame game;
    private final PileChooser[] choosers;
    private final PickTracker[] trackers;
    private final WinstonListener listener;
    private final Executor executor;
    private final long pauseMillis;
    private volatile boolean stopped;

    /**
     * @param choosers one per seat; the human's entry is ignored and may be null
     * @param trackers one per seat; the human's entry may be null
     * @param pauseMillis how long to wait before each AI turn, so a screen can show it; 0 for none
     */
    public WinstonRunner(WinstonGame game, PileChooser[] choosers, PickTracker[] trackers,
                         WinstonListener listener, Executor executor, long pauseMillis) {
        this.game = game;
        this.choosers = choosers;
        this.trackers = trackers;
        this.listener = listener;
        this.executor = executor;
        this.pauseMillis = pauseMillis;
    }

    public WinstonGame game() {
        return game;
    }

    public PickTracker trackerOf(int seat) {
        return trackers[seat];
    }

    /** Sends the first events and plays AI seats until the human is up. */
    public void start() {
        executor.execute(() -> {
            deliver(game.start());
            playAi();
        });
    }

    /** The human takes the pile in front of them. Ignored when it is not the human's turn. */
    public void take() {
        humanMove(true);
    }

    /** The human passes the pile in front of them. Ignored when it is not the human's turn. */
    public void pass() {
        humanMove(false);
    }

    /** Ends the draft at the next turn. */
    public void stop() {
        stopped = true;
    }

    private void humanMove(boolean take) {
        executor.execute(() -> {
            if (stopped || game.isFinished() || game.currentSeat() != WinstonGame.HUMAN) {
                return;
            }
            deliver(take ? game.take() : game.pass());
            playAi();
        });
    }

    private void playAi() {
        while (!stopped && !game.isFinished() && game.currentSeat() != WinstonGame.HUMAN) {
            pause();
            int seat = game.currentSeat();
            PickTracker tracker = trackers[seat];
            List<PaperCard> pool = game.poolOf(seat);
            int before = pool.size();
            boolean take = choosers[seat].take(game.view(), pool, tracker);
            deliver(take ? game.take() : game.pass());
            if (pool.size() > before) {
                tracker.tookCards(List.copyOf(pool.subList(before, pool.size())));
            }
        }
    }

    private void pause() {
        if (pauseMillis > 0) {
            try {
                Thread.sleep(pauseMillis);
            } catch (InterruptedException e) {
                stopped = true;
                Thread.currentThread().interrupt();
            }
        }
    }

    private void deliver(List<WinstonEvent> events) {
        for (WinstonEvent event : events) {
            listener.onEvent(event);
        }
    }
}
