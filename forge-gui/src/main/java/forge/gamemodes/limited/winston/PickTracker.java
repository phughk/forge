package forge.gamemodes.limited.winston;

import forge.card.ColorSet;
import forge.card.MagicColor;
import forge.item.PaperCard;

import java.util.ArrayList;
import java.util.List;
import java.util.function.ToDoubleFunction;

/**
 * One seat's running idea of what is good: the colours it has been taking and how strong the cards
 * it sees are. In a cube of strong cards the bar rises, so a mediocre or off-colour pile is passed.
 */
public final class PickTracker {
    private static final double START_BAR = 50;
    private static final double EASE = 0.15;

    private final ToDoubleFunction<PaperCard> scorer;
    private final double[] colorWeight = new double[MagicColor.WUBRG.length];
    private double average = START_BAR;
    private int taken;

    public PickTracker(ToDoubleFunction<PaperCard> scorer) {
        this.scorer = scorer;
    }

    /** Learns from cards the seat has just received. */
    public void tookCards(List<PaperCard> cards) {
        for (PaperCard card : cards) {
            double score = Math.max(1, scorer.applyAsDouble(card));
            ColorSet colors = card.getRules().getDeckbuildingColors();
            for (int i = 0; i < MagicColor.WUBRG.length; i++) {
                if (colors.hasAnyColor(MagicColor.WUBRG[i])) {
                    colorWeight[i] += score;
                }
            }
            taken++;
        }
    }

    /** Learns from cards the seat has looked at, taken or not. */
    public void sawCards(List<PaperCard> cards) {
        for (PaperCard card : cards) {
            average += EASE * (scorer.applyAsDouble(card) - average);
        }
    }

    /** The typical score of a card seen so far. A card well below it is not worth a pick. */
    public double bar() {
        return average;
    }

    public int takenCount() {
        return taken;
    }

    /** The share of the seat's picks in {@code colour}, 0 to 1. */
    public double colorShare(byte colour) {
        double total = 0;
        for (double w : colorWeight) {
            total += w;
        }
        if (total == 0) {
            return 0;
        }
        for (int i = 0; i < MagicColor.WUBRG.length; i++) {
            if (MagicColor.WUBRG[i] == colour) {
                return colorWeight[i] / total;
            }
        }
        return 0;
    }

    /** The two heaviest colours so far, strongest first; fewer when the seat has taken fewer. */
    public List<Byte> colors() {
        List<Byte> result = new ArrayList<>();
        boolean[] used = new boolean[colorWeight.length];
        for (int n = 0; n < 2; n++) {
            int best = -1;
            for (int i = 0; i < colorWeight.length; i++) {
                if (!used[i] && colorWeight[i] > 0 && (best < 0 || colorWeight[i] > colorWeight[best])) {
                    best = i;
                }
            }
            if (best < 0) {
                break;
            }
            used[best] = true;
            result.add(MagicColor.WUBRG[best]);
        }
        return result;
    }
}
