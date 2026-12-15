package forge.gamemodes.limited.winston;

import forge.deck.Deck;
import forge.gamemodes.limited.BoosterDeckBuilder;
import forge.gamemodes.limited.DeckColors;
import forge.item.PaperCard;

import java.util.ArrayList;
import java.util.List;

/** Builds a deck for an AI seat from the cards it took, in the colours it was taking. */
public final class WinstonDeckBuilder {
    private WinstonDeckBuilder() {
    }

    /** @param landSet the set to take basic lands from, or null for any */
    public static Deck buildDeck(List<PaperCard> pool, PickTracker tracker, String landSet) {
        DeckColors colors = new DeckColors();
        colors.setColorsByList(tracker.colors());
        return new BoosterDeckBuilder(new ArrayList<>(pool), colors).buildDeck(landSet);
    }
}
