package forge.gamemodes.limited.winston;

import forge.deck.Deck;
import forge.deck.DeckGroup;
import forge.deck.DeckSection;
import forge.gamemodes.limited.winston.WinstonDraftView.PileInfo;
import forge.item.PaperCard;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.function.BiFunction;

/**
 * Turns the events of a Winston draft into calls on a view. Events arrive on the runner's thread and
 * are handed to the {@code ui} executor, so a view is only ever called from its own thread. It also
 * builds the saved deck group when the draft is over.
 */
public final class WinstonDraftController implements WinstonListener {
    private final WinstonDraftView view;
    private final WinstonGame game;
    private final Executor ui;
    private final BiFunction<String, Object[], String> text;
    private final String landSet;

    private WinstonRunner runner;
    private final int[] sizes = new int[WinstonGame.PILES];
    private int deck;
    private int evaluated = -1;
    private List<PaperCard> evaluatedCards;
    private final List<PaperCard> pool = new ArrayList<>();
    private boolean finished;

    /**
     * @param text finds a localized message by key and arguments
     * @param landSet the set AI decks take basic lands from, or null
     */
    public WinstonDraftController(WinstonDraftView view, WinstonGame game, Executor ui,
                                  BiFunction<String, Object[], String> text, String landSet) {
        this.view = view;
        this.game = game;
        this.ui = ui;
        this.text = text;
        this.landSet = landSet;
        for (int i = 0; i < sizes.length; i++) {
            sizes[i] = game.pileSize(i);
        }
        deck = game.deckSize();
    }

    /** Connects the runner that plays the AI seats and receives the human's moves. */
    public void attach(WinstonRunner runner) {
        this.runner = runner;
    }

    public boolean isFinished() {
        return finished;
    }

    // ---- from the screen

    public void onTake() {
        view.setActionsEnabled(false);
        runner.take();
    }

    public void onPass() {
        view.setActionsEnabled(false);
        runner.pass();
    }

    /** The player left the draft. */
    public void onCancel() {
        if (runner != null) {
            runner.stop();
        }
    }

    // ---- from the runner

    @Override
    public void onEvent(WinstonEvent event) {
        ui.execute(() -> handle(event));
    }

    private void handle(WinstonEvent event) {
        if (event instanceof WinstonEvent.Started started) {
            refreshPiles();
            view.showDeck(deck);
            view.showLogLine(text.apply("lblWinstonFirstSeat", new Object[] {seatName(started.firstSeat())}));
        } else if (event instanceof WinstonEvent.TurnStarted turn) {
            boolean mine = turn.seat() == WinstonGame.HUMAN;
            evaluatedCards = null;
            view.showStatus(mine ? text.apply("lblWinstonYourTurn", new Object[0])
                    : text.apply("lblWinstonTheirTurn", new Object[] {seatName(turn.seat())}));
            if (!mine) {
                view.setActionsEnabled(false);
            }
        } else if (event instanceof WinstonEvent.PileShown shown) {
            evaluated = shown.pile();
            sizes[shown.pile()] = shown.size();
            refreshPiles();
            if (shown.seat() == WinstonGame.HUMAN) {
                view.showStatus(text.apply("lblWinstonEvaluating", new Object[] {shown.pile() + 1}));
            }
        } else if (event instanceof WinstonEvent.HumanSees sees) {
            evaluatedCards = sees.cards();
            refreshPiles();
            view.setActionsEnabled(true);
        } else if (event instanceof WinstonEvent.Passed passed) {
            if (passed.newSize() > sizes[passed.pile()]) {
                deck--;
            }
            sizes[passed.pile()] = passed.newSize();
            if (passed.seat() != WinstonGame.HUMAN) {
                view.flashPile(passed.pile(), false);
                view.showLogLine(text.apply("lblWinstonOppPassed",
                        new Object[] {seatName(passed.seat()), passed.pile() + 1}));
            }
            view.showDeck(deck);
        } else if (event instanceof WinstonEvent.Took took) {
            sizes[took.pile()] = 0;
            if (took.seat() != WinstonGame.HUMAN) {
                view.flashPile(took.pile(), true);
                view.showLogLine(text.apply("lblWinstonOppTook",
                        new Object[] {seatName(took.seat()), took.pile() + 1, took.count()}));
            }
            refreshPiles();
        } else if (event instanceof WinstonEvent.PileRefilled refilled) {
            sizes[refilled.pile()] = refilled.newSize();
            deck--;
            view.showDeck(deck);
            refreshPiles();
        } else if (event instanceof WinstonEvent.BlindDrew blind) {
            deck--;
            view.showLogLine(blind.seat() == WinstonGame.HUMAN
                    ? text.apply("lblWinstonYouBlind", new Object[0])
                    : text.apply("lblWinstonOppBlind", new Object[] {seatName(blind.seat())}));
            view.showDeck(deck);
        } else if (event instanceof WinstonEvent.HumanGained gained) {
            pool.addAll(gained.cards());
            view.showPool(List.copyOf(pool));
        } else if (event instanceof WinstonEvent.Finished) {
            finished = true;
            evaluated = -1;
            evaluatedCards = null;
            view.setActionsEnabled(false);
            refreshPiles();
            view.showFinished();
        }
    }

    private void refreshPiles() {
        List<PileInfo> piles = new ArrayList<>();
        for (int i = 0; i < sizes.length; i++) {
            boolean isEvaluated = i == evaluated;
            piles.add(new PileInfo(i, sizes[i], isEvaluated, isEvaluated ? evaluatedCards : null));
        }
        view.showPiles(piles);
    }

    private String seatName(int seat) {
        return seat == WinstonGame.HUMAN ? text.apply("lblWinstonYou", new Object[0])
                : text.apply("lblWinstonAiSeat", new Object[] {seat});
    }

    // ---- after the draft

    /** The human's cards so far. */
    public List<PaperCard> pool() {
        return List.copyOf(pool);
    }

    /** A deck whose sideboard is the human's pool, ready for the deck editor. */
    public Deck humanDeck(String name) {
        Deck result = new Deck(name);
        result.getOrCreate(DeckSection.Sideboard).addAllFlat(pool);
        return result;
    }

    /** The human's deck and one built deck for every AI seat, in seat order. Builds the AI decks now. */
    public DeckGroup finishedGroup(String name, Deck humanDeck) {
        DeckGroup group = new DeckGroup(name);
        group.setHumanDeck(humanDeck);
        for (int seat = 1; seat < game.seats(); seat++) {
            group.addAiDeck(WinstonDeckBuilder.buildDeck(game.poolOf(seat), runner.trackerOf(seat), landSet));
        }
        return group;
    }
}
