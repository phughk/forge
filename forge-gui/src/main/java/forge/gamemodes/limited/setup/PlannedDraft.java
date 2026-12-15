package forge.gamemodes.limited.setup;

import forge.card.PickRule;

import java.util.List;

/** A validated draft whose packs are already built. */
public record PlannedDraft(int pod, List<PrebuiltRound> rounds, List<PickRule> pickRules, String landSet,
                           String rankingsFile, String productName, long seed, List<String> log) {
}
