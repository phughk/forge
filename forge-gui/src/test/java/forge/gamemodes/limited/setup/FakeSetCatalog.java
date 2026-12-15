package forge.gamemodes.limited.setup;

import forge.card.PickRule;

import java.util.Date;
import java.util.List;

/** Three sets and two cubes, enough to exercise the cascade without the card database. */
final class FakeSetCatalog implements SetCatalog {
    @Override
    public String newestBoosterSet(Date today) {
        return "BBB";
    }

    @Override
    public List<String> setsWithBoosters(boolean showAll) {
        return showAll ? List.of("BBB", "SPD", "AAA", "NOB") : List.of("BBB", "SPD", "AAA");
    }

    @Override
    public List<String> boostersOf(String code) {
        switch (code) {
            case "AAA": return List.of("Draft");
            case "BBB": return List.of("Play", "Collector");
            case "SPD": return List.of("Play");
            default: return List.of();
        }
    }

    @Override
    public int recommendedPod(String code) {
        return code.equals("SPD") ? 4 : 8;
    }

    @Override
    public PickRule pickDefault(String code, int pod) {
        return code.equals("SPD") && pod == 4 ? PickRule.of(2) : PickRule.of(1);
    }

    @Override
    public List<String> cubeNames() {
        return List.of("Single", "Five");
    }

    @Override
    public boolean cubeSingleton(String name) {
        return name.equals("Single");
    }

    @Override
    public int cubeNumPacks(String name) {
        return name.equals("Five") ? 5 : 3;
    }

    @Override
    public int cubePod(String name) {
        return name.equals("Five") ? 4 : 8;
    }

    @Override
    public String cubeRankings(String name) {
        return name.equals("Five") ? "five_rankings.txt" : null;
    }

    @Override
    public String landSetOf(PackSource source) {
        return source instanceof PackSource.SetSource set ? set.code() : "LND";
    }
}
