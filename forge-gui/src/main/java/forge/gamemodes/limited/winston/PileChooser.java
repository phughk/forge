package forge.gamemodes.limited.winston;

import forge.item.PaperCard;

import java.util.List;

/** Decides, for one AI seat, whether to take the pile in front of it. Models can implement this. */
public interface PileChooser {
    /**
     * @param pile what the seat can see
     * @param pool the cards the seat has taken so far
     * @param tracker the seat's running estimate of what a good pick is
     * @return true to take the pile, false to pass it
     */
    boolean take(PileView pile, List<PaperCard> pool, PickTracker tracker);
}
