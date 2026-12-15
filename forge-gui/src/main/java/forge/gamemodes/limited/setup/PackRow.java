package forge.gamemodes.limited.setup;

import forge.card.PickRule;

/** One row of the setup: a source, a wanted booster type and a pick rule (null while the set default applies). */
public record PackRow(Field<PackSource> source, Field<BoosterChoice> booster, PickRule pick) {
    PackRow withSource(Field<PackSource> source) {
        return new PackRow(source, booster, pick);
    }

    PackRow withBooster(Field<BoosterChoice> booster) {
        return new PackRow(source, booster, pick);
    }

    PackRow withPick(PickRule pick) {
        return new PackRow(source, booster, pick);
    }

    boolean hasHandSetField() {
        return source.manual() || booster.manual() || pick != null;
    }
}
