package forge.gamemodes.limited.winston;

import forge.item.PaperCard;

import java.util.List;

/** What {@link WinstonDraftController} needs from a screen. Nothing here depends on Swing or libGDX. */
public interface WinstonDraftView {
    /**
     * One pile.
     *
     * @param index 0 to 2
     * @param size how many cards it holds
     * @param evaluated true for the pile in front of the current seat
     * @param cards the cards, only for the pile the human is evaluating; null otherwise
     */
    record PileInfo(int index, int size, boolean evaluated, List<PaperCard> cards) { }

    void showPiles(List<PileInfo> piles);

    void showDeck(int cardsLeft);

    /** One line about whose turn it is, or what the human can do. */
    void showStatus(String status);

    /** One line about what an AI seat just did. */
    void showLogLine(String line);

    /** The human's pool so far, newest cards last. */
    void showPool(List<PaperCard> pool);

    void setActionsEnabled(boolean enabled);

    void showFinished();

    /** An AI seat just decided on {@code pile}: flash it green when taken, red when passed. */
    default void flashPile(int pile, boolean taken) {
    }
}
