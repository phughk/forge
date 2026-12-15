package forge.gamemodes.limited.setup;

import forge.card.PickRule;

import java.util.Date;
import java.util.List;

/** The set and cube data the cascade reads, so that it can run against a fake without the card database. */
public interface SetCatalog {
    /** Code of the newest Core or Expansion set with a draftable booster not dated after {@code today}, or null. */
    String newestBoosterSet(Date today);

    /** Set codes for the set picker, newest first; {@code showAll} adds sets without booster data. */
    List<String> setsWithBoosters(boolean showAll);

    /** Booster product names of a set, in product order; empty when the set has no booster data. */
    List<String> boostersOf(String code);

    int recommendedPod(String code);

    PickRule pickDefault(String code, int pod);

    List<String> cubeNames();

    boolean cubeSingleton(String name);

    int cubeNumPacks(String name);

    /** The cube's {@code NumPlayers}, or 8 when it has none. */
    int cubePod(String name);

    /** The cube's custom rankings file name, or null. */
    String cubeRankings(String name);

    /** The land set code for a source: a set's own code when it has basic lands, a cube's land set, or null for "pick any". */
    String landSetOf(PackSource source);

    /** Names of the blocks that can fill the rows; none by default. */
    default List<String> blockNames() {
        return List.of();
    }

    /** One set code per pack of the block's draft, in pack order. */
    default List<String> blockPacks(String block) {
        return List.of();
    }

    /** How many cards the cube lists, each listed copy counted once; 0 when unknown. */
    default int cubeCardCount(String name) {
        return 0;
    }

    /** How many cards one pack of the cube holds; 0 when unknown. */
    default int cubePackSize(String name) {
        return 0;
    }
}
