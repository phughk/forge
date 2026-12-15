package forge.gamemodes.limited.setup;

import forge.item.PaperCard;
import forge.item.generation.IUnOpenedProduct;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** The packs of one round, already built; each {@link #get()} hands out the next pack. */
public final class PrebuiltRound implements IUnOpenedProduct {
    private final List<List<PaperCard>> packs;
    private int next = 0;

    public PrebuiltRound(List<List<PaperCard>> packs) {
        this.packs = new ArrayList<>(packs);
    }

    @Override
    public List<PaperCard> get() {
        if (next >= packs.size()) {
            throw new IllegalStateException("All " + packs.size() + " packs of this round were already handed out");
        }
        return packs.get(next++);
    }

    /** The packs in order, without consuming them. */
    public List<List<PaperCard>> peekPacks() {
        return Collections.unmodifiableList(packs);
    }
}
