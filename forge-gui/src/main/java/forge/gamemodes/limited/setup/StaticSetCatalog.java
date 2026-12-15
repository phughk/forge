package forge.gamemodes.limited.setup;

import forge.StaticData;
import forge.card.CardEdition;
import forge.card.PickRule;
import forge.gamemodes.limited.BoosterDraft;
import forge.model.CardBlock;
import forge.model.FModel;
import forge.gamemodes.limited.CustomLimited;
import forge.gamemodes.limited.setup.PackSource.CubeSource;
import forge.gamemodes.limited.setup.PackSource.SetSource;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** {@link SetCatalog} over the real card database and the cube files. */
public class StaticSetCatalog implements SetCatalog {
    private Map<String, CustomLimited> cubes;

    private CardEdition.Collection editions() {
        return StaticData.instance().getEditions();
    }

    /** The cubes by name, loaded on first use. */
    public synchronized Map<String, CustomLimited> cubes() {
        if (cubes == null) {
            Map<String, CustomLimited> byName = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
            for (CustomLimited cube : BoosterDraft.getCubes()) {
                byName.put(cube.getName(), cube);
            }
            cubes = byName;
        }
        return cubes;
    }

    @Override
    public String newestBoosterSet(Date today) {
        CardEdition newest = editions().getNewestBoosterSet(today);
        return newest == null ? null : newest.getCode();
    }

    @Override
    public List<String> setsWithBoosters(boolean showAll) {
        List<String> codes = new ArrayList<>();
        for (CardEdition edition : editions().getOrderedEditions()) {
            if (showAll || edition.hasBoosterTemplate()) {
                codes.add(edition.getCode());
            }
        }
        return codes;
    }

    @Override
    public List<String> boostersOf(String code) {
        CardEdition edition = editions().get(code);
        if (edition == null) {
            return Collections.emptyList();
        }
        List<String> types = new ArrayList<>(edition.getAvailableBoosterTypes());
        Collections.sort(types);
        // Play, then Draft, then the rest alphabetically
        for (String first : new String[] {"Draft", "Play"}) {
            if (types.remove(first)) {
                types.add(0, first);
            }
        }
        return types;
    }

    @Override
    public int recommendedPod(String code) {
        CardEdition edition = editions().get(code);
        return edition == null ? DraftSetup.MAX_POD : edition.getDraftOptions().getRecommendedPodSize();
    }

    @Override
    public PickRule pickDefault(String code, int pod) {
        CardEdition edition = editions().get(code);
        return edition == null ? PickRule.of(1) : edition.getDraftOptions().getPickRule(pod);
    }

    @Override
    public List<String> cubeNames() {
        return new ArrayList<>(cubes().keySet());
    }

    private CustomLimited cube(String name) {
        return cubes().get(name);
    }

    @Override
    public boolean cubeSingleton(String name) {
        CustomLimited cube = cube(name);
        return cube != null && cube.isSingleton();
    }

    @Override
    public int cubeNumPacks(String name) {
        CustomLimited cube = cube(name);
        return cube == null ? 0 : cube.getNumPacks();
    }

    @Override
    public int cubePod(String name) {
        CustomLimited cube = cube(name);
        return cube == null || cube.getNumPlayers() == 0 ? DraftSetup.MAX_POD : cube.getNumPlayers();
    }

    @Override
    public String cubeRankings(String name) {
        CustomLimited cube = cube(name);
        return cube == null ? null : cube.getCustomRankingsFileName();
    }

    @Override
    public List<String> blockNames() {
        List<String> names = new ArrayList<>();
        for (CardBlock block : FModel.getBlocks()) {
            if (block.getCntBoostersDraft() > 0) {
                names.add(block.getName());
            }
        }
        return names;
    }

    @Override
    public List<String> blockPacks(String name) {
        List<String> codes = new ArrayList<>();
        for (CardBlock block : FModel.getBlocks()) {
            if (block.getName().equals(name)) {
                List<CardEdition> sets = block.getSets();
                for (int i = 0; i < block.getCntBoostersDraft() && !sets.isEmpty(); i++) {
                    codes.add(sets.get(Math.min(i, sets.size() - 1)).getCode());
                }
            }
        }
        return codes;
    }

    @Override
    public int cubeCardCount(String name) {
        CustomLimited cube = cube(name);
        return cube == null ? 0 : cube.getCardPool().toFlatList().size();
    }

    @Override
    public int cubePackSize(String name) {
        CustomLimited cube = cube(name);
        return cube == null ? 0 : cube.getSealedProductTemplate().getNumberOfCardsExpected();
    }

    @Override
    public String landSetOf(PackSource source) {
        if (source instanceof SetSource set) {
            CardEdition edition = editions().get(set.code());
            return edition != null && edition.hasBasicLands() ? edition.getCode() : null;
        }
        CustomLimited cube = cube(((CubeSource) source).name());
        return cube == null ? null : cube.getLandSetCode();
    }
}
