package forge.gamemodes.limited.winston;

import forge.card.MagicColor;
import forge.gamemodes.limited.setup.PlannedDraft;
import forge.gamemodes.limited.setup.PrebuiltRound;
import forge.item.PaperCard;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.Random;

/**
 * The rules of an N-seat Winston draft. It runs on one thread and never waits. Seat 0 is the human;
 * play goes clockwise (0, 1, 2, ...) from a random first seat.
 *
 * <p>A turn looks at pile 1, 2, 3 in order. Passing adds a deck card to the pile. Passing all three
 * takes the top deck card, blind. Taking gives the seat the pile and puts one deck card on it. The
 * draft ends when the piles and the deck are empty.
 */
public final class WinstonGame {
    public static final int PILES = 3;
    public static final int HUMAN = 0;

    private final int seats;
    private final List<List<PaperCard>> piles = new ArrayList<>();
    private final Deque<PaperCard> deck = new ArrayDeque<>();
    private final List<List<PaperCard>> pools = new ArrayList<>();
    private int seat;
    private int active;
    private boolean finished;
    /** Basic lands that were left out when the deck was built. */
    private final int basicsDropped;

    /** Builds the deck from every pack of the plan: all packs together, basic lands out, shuffled. */
    public static WinstonGame fromPlan(PlannedDraft plan, long seed) {
        List<PaperCard> cards = new ArrayList<>();
        int basics = 0;
        for (PrebuiltRound round : plan.rounds()) {
            for (List<PaperCard> pack : round.peekPacks()) {
                for (PaperCard card : pack) {
                    if (MagicColor.Constant.BASIC_LANDS.contains(card.getName())) {
                        basics++;
                    } else {
                        cards.add(card);
                    }
                }
            }
        }
        return new WinstonGame(cards, plan.pod(), new Random(seed), basics);
    }

    /** @param cards the deck, before shuffling; the first three of the shuffled deck start the piles */
    public WinstonGame(List<PaperCard> cards, int seats, Random random, int basicsDropped) {
        if (seats < 2) {
            throw new IllegalArgumentException("Winston needs at least 2 seats: " + seats);
        }
        if (cards.size() < PILES) {
            throw new IllegalArgumentException("Winston needs at least " + PILES + " cards: " + cards.size());
        }
        this.seats = seats;
        this.basicsDropped = basicsDropped;
        List<PaperCard> shuffled = new ArrayList<>(cards);
        Collections.shuffle(shuffled, random);
        deck.addAll(shuffled);
        for (int i = 0; i < PILES; i++) {
            List<PaperCard> pile = new ArrayList<>();
            pile.add(deck.pop());
            piles.add(pile);
        }
        for (int i = 0; i < seats; i++) {
            pools.add(new ArrayList<>());
        }
        this.seat = random.nextInt(seats);
        this.active = 0;
    }

    // ---- queries

    public int seats() {
        return seats;
    }

    public int currentSeat() {
        return seat;
    }

    public int activePile() {
        return active;
    }

    public int pileSize(int pile) {
        return piles.get(pile).size();
    }

    public List<Integer> pileSizes() {
        List<Integer> sizes = new ArrayList<>();
        for (List<PaperCard> pile : piles) {
            sizes.add(pile.size());
        }
        return sizes;
    }

    public int deckSize() {
        return deck.size();
    }

    public boolean isFinished() {
        return finished;
    }

    public int basicsDropped() {
        return basicsDropped;
    }

    public List<PaperCard> poolOf(int forSeat) {
        return Collections.unmodifiableList(pools.get(forSeat));
    }

    /** What the current seat can see. The caller decides which seats get to use it. */
    public PileView view() {
        return new PileView(active, Collections.unmodifiableList(piles.get(active)), pileSizes(), deck.size());
    }

    // ---- commands

    /** The events that start the draft: who goes first, and the first pile. */
    public List<WinstonEvent> start() {
        List<WinstonEvent> events = new ArrayList<>();
        events.add(new WinstonEvent.Started(seats, seat));
        beginTurn(events);
        return events;
    }

    /** The current seat takes the pile in front of it. */
    public List<WinstonEvent> take() {
        requireRunning();
        List<WinstonEvent> events = new ArrayList<>();
        List<PaperCard> pile = piles.get(active);
        int count = pile.size();
        List<PaperCard> gained = new ArrayList<>(pile);
        pools.get(seat).addAll(gained);
        pile.clear();
        events.add(new WinstonEvent.Took(seat, active, count));
        if (seat == HUMAN) {
            events.add(new WinstonEvent.HumanGained(gained));
        }
        if (!deck.isEmpty()) {
            pile.add(deck.pop());
            events.add(new WinstonEvent.PileRefilled(active, pile.size()));
        }
        endTurn(events);
        return events;
    }

    /** The current seat passes the pile in front of it. */
    public List<WinstonEvent> pass() {
        requireRunning();
        if (deck.isEmpty() && nextNonEmptyAfter(active) < 0) {
            // Nothing is left to add and no pile is left to look at: the seat must take this one,
            // or a draft in which everyone passes would never end.
            return take();
        }
        List<WinstonEvent> events = new ArrayList<>();
        List<PaperCard> pile = piles.get(active);
        if (!deck.isEmpty()) {
            pile.add(deck.pop());
        }
        events.add(new WinstonEvent.Passed(seat, active, pile.size()));
        int next = nextNonEmptyAfter(active);
        if (next >= 0) {
            active = next;
            show(events);
            return events;
        }
        if (!deck.isEmpty()) {
            PaperCard card = deck.pop();
            pools.get(seat).add(card);
            events.add(new WinstonEvent.BlindDrew(seat));
            if (seat == HUMAN) {
                events.add(new WinstonEvent.HumanGained(List.of(card)));
            }
        }
        endTurn(events);
        return events;
    }

    // ---- internals

    private void requireRunning() {
        if (finished) {
            throw new IllegalStateException("The draft is finished");
        }
    }

    private int nextNonEmptyAfter(int pile) {
        for (int i = pile + 1; i < PILES; i++) {
            if (!piles.get(i).isEmpty()) {
                return i;
            }
        }
        return -1;
    }

    private void endTurn(List<WinstonEvent> events) {
        seat = (seat + 1) % seats;
        active = -1;
        int first = nextNonEmptyAfter(-1);
        if (first < 0 && deck.isEmpty()) {
            finished = true;
            events.add(new WinstonEvent.Finished());
            return;
        }
        active = first;
        beginTurn(events);
    }

    private void beginTurn(List<WinstonEvent> events) {
        events.add(new WinstonEvent.TurnStarted(seat));
        show(events);
    }

    private void show(List<WinstonEvent> events) {
        List<PaperCard> pile = piles.get(active);
        events.add(new WinstonEvent.PileShown(seat, active, pile.size()));
        if (seat == HUMAN) {
            events.add(new WinstonEvent.HumanSees(active, List.copyOf(pile)));
        }
    }
}
