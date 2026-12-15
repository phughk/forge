package forge.gamemodes.limited.winston;

import forge.item.PaperCard;

import java.util.List;

/**
 * What a seat can see when it decides: the cards of the pile in front of it, and only the sizes of the
 * other piles and the deck. It never holds the deck or the other piles' cards.
 */
public record PileView(int pile, List<PaperCard> cards, List<Integer> pileSizes, int deckSize) {
}
