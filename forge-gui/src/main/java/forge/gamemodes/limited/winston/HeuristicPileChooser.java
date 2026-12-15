package forge.gamemodes.limited.winston;

import forge.card.ColorSet;
import forge.item.PaperCard;

import java.util.List;
import java.util.Random;
import java.util.function.ToDoubleFunction;

/**
 * Values a pile by the strength of its cards, discounting cards outside the seat's colours, and
 * compares that with what a blind draw is likely to be worth. Each seat has a small random "greed",
 * so seats do not all decide alike.
 */
public final class HeuristicPileChooser implements PileChooser {
    private static final double OFF_COLOR = 0.35;
    private static final double EARLY_OFF_COLOR = 0.85;
    private static final int EARLY_PICKS = 6;

    private final ToDoubleFunction<PaperCard> scorer;
    private final double greed;

    /** @param greed how much better than a blind draw a pile must look, as a fraction; 0 to about 0.3 */
    public HeuristicPileChooser(ToDoubleFunction<PaperCard> scorer, double greed) {
        this.scorer = scorer;
        this.greed = greed;
    }

    public static HeuristicPileChooser forSeat(ToDoubleFunction<PaperCard> scorer, Random random) {
        return new HeuristicPileChooser(scorer, 0.3 * random.nextDouble());
    }

    @Override
    public boolean take(PileView pile, List<PaperCard> pool, PickTracker tracker) {
        tracker.sawCards(pile.cards());
        double value = 0;
        for (PaperCard card : pile.cards()) {
            value += worth(card, tracker);
        }
        double blind = Math.max(0, tracker.bar() * 0.5);
        return value > blind * (1 + greed);
    }

    /** What one card adds to a pile: its score above half the bar, cut when it is outside the seat's colours. */
    double worth(PaperCard card, PickTracker tracker) {
        double score = scorer.applyAsDouble(card) * fit(card, tracker);
        return Math.max(0, score - tracker.bar() * 0.5);
    }

    private static double fit(PaperCard card, PickTracker tracker) {
        ColorSet colors = card.getRules().getDeckbuildingColors();
        if (colors.isColorless()) {
            return 1;
        }
        List<Byte> mine = tracker.colors();
        if (mine.isEmpty()) {
            return 1;
        }
        for (byte colour : mine) {
            if (colors.hasAnyColor(colour)) {
                return 1;
            }
        }
        return tracker.takenCount() < EARLY_PICKS ? EARLY_OFF_COLOR : OFF_COLOR;
    }
}
