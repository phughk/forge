package forge.gamemodes.limited;

import forge.StaticData;
import forge.card.DraftOptions;
import forge.card.PickRule;
import forge.deck.CardPool;
import forge.deck.DeckSection;
import forge.gamemodes.limited.setup.PlannedDraft;
import forge.gamemodes.limited.setup.PrebuiltRound;
import forge.item.PaperCard;
import forge.net.TestUtils;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;

import java.util.ArrayList;
import java.util.List;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

public class BoosterDraftPickRuleTest {
    private List<PaperCard> universe;

    @BeforeClass
    public void init() {
        TestUtils.ensureFModelInitialized();
        universe = new ArrayList<>();
        for (PaperCard card : StaticData.instance().getCommonCards().getUniqueCards()) {
            universe.add(card);
            if (universe.size() >= 2000) {
                break;
            }
        }
    }

    @AfterMethod(alwaysRun = true)
    public void clearStatics() {
        IBoosterDraft.LAND_SET_CODE[0] = null;
        IBoosterDraft.CUSTOM_RANKINGS_FILE[0] = null;
    }

    private PrebuiltRound round(int pod, int packSize, int offset) {
        List<List<PaperCard>> packs = new ArrayList<>();
        for (int seat = 0; seat < pod; seat++) {
            int start = offset + seat * packSize;
            packs.add(new ArrayList<>(universe.subList(start, start + packSize)));
        }
        return new PrebuiltRound(packs);
    }

    private BoosterDraft draft(int pod, int packSize, PickRule... rules) {
        List<PrebuiltRound> rounds = new ArrayList<>();
        for (int r = 0; r < rules.length; r++) {
            rounds.add(round(pod, packSize, r * pod * packSize));
        }
        return BoosterDraft.createDraft(new PlannedDraft(pod, rounds, List.of(rules), null, null, "test", 1, List.of()));
    }

    /** The pack id and size offered at each human pick, until the draft ends or {@code limit} picks. */
    private static List<int[]> play(BoosterDraft draft, int limit) {
        List<int[]> offered = new ArrayList<>();
        while (offered.size() < limit) {
            CardPool pool = draft.nextChoice();
            if (pool == null) {
                break;
            }
            offered.add(new int[] {draft.getCurrentBoosterIndex(), pool.countAll()});
            draft.setChoice(pool.toFlatList().get(0), DeckSection.Sideboard);
        }
        return offered;
    }

    private static List<Integer> sizes(List<int[]> offered) {
        List<Integer> sizes = new ArrayList<>();
        for (int[] entry : offered) {
            sizes.add(entry[1]);
        }
        return sizes;
    }

    private static int distinctPacks(List<int[]> offered, int from, int to) {
        return (int) offered.subList(from, to).stream().map(e -> e[0]).distinct().count();
    }

    @Test
    public void passAfterEveryPickAtPickOne() {
        List<int[]> offered = play(draft(4, 15, PickRule.of(1)), 6);
        assertEquals(sizes(offered), List.of(15, 14, 13, 12, 11, 10));
        assertEquals(distinctPacks(offered, 0, 4), 4);
    }

    @Test
    public void keepThePackForASecondPickAtPickTwo() {
        List<int[]> offered = play(draft(4, 15, PickRule.of(2)), 8);
        assertEquals(sizes(offered), List.of(15, 14, 13, 12, 11, 10, 9, 8));
        assertEquals(offered.get(0)[0], offered.get(1)[0]);
        assertEquals(offered.get(2)[0], offered.get(3)[0]);
        assertTrue(offered.get(1)[0] != offered.get(2)[0]);
    }

    @Test
    public void takeThreeFromAFifteenCardPack() {
        List<int[]> offered = play(draft(4, 15, PickRule.of(3)), 9);
        assertEquals(sizes(offered), List.of(15, 14, 13, 12, 11, 10, 9, 8, 7));
        assertEquals(distinctPacks(offered, 0, 3), 1);
        assertEquals(distinctPacks(offered, 3, 6), 1);
    }

    @Test
    public void takeTwoOnlyOnTheFirstPassForFirstPick() {
        List<int[]> offered = play(draft(4, 15, PickRule.FIRST_PICK), 8);
        assertEquals(sizes(offered), List.of(15, 14, 13, 12, 11, 10, 9, 8));
        assertEquals(offered.get(0)[0], offered.get(1)[0]);
        assertTrue(offered.get(2)[0] != offered.get(3)[0]);
    }

    @Test
    public void moveOnWhenAPackRunsOutMidPass() {
        BoosterDraft draft = draft(4, 5, PickRule.of(2));
        List<int[]> offered = play(draft, 40);
        assertEquals(sizes(offered), List.of(5, 4, 3, 2, 1));
        assertFalse(draft.hasNextChoice());
    }

    @Test
    public void switchTheRuleBetweenRounds() {
        BoosterDraft draft = draft(4, 6, PickRule.of(1), PickRule.of(2));
        List<int[]> offered = play(draft, 40);
        assertEquals(offered.size(), 12);
        assertEquals(distinctPacks(offered, 0, 2), 2);
        assertEquals(distinctPacks(offered, 6, 8), 1);
    }

    @Test
    public void countPicksPerPassOnThePack() {
        DraftPack pack = new DraftPack(new ArrayList<>(universe.subList(0, 15)), 0);
        pack.countPick();
        assertEquals(pack.getPicksThisPass(), 1);
        pack.startNextPass();
        assertEquals(pack.getPass(), 1);
        assertEquals(pack.getPicksThisPass(), 0);
    }

    @Test
    public void keepPickingWithTheConvertedLegacyRuleAtPodFour() {
        BoosterDraft draft = new BoosterDraft(LimitedPoolType.Block, 4);
        draft.product.add(round(4, 15, 0));
        draft.setDoublePick(DraftOptions.DoublePick.WHEN_POD_SIZE_IS_4);
        draft.initializeBoosters();
        assertEquals(sizes(play(draft, 4)), List.of(15, 14, 13, 12));
        BoosterDraft pickOne = new BoosterDraft(LimitedPoolType.Block, 4);
        pickOne.product.add(round(4, 15, 0));
        pickOne.setDoublePick(DraftOptions.DoublePick.WHEN_POD_SIZE_IS_4);
        pickOne.setPodSize(3);
        pickOne.initializeBoosters();
        assertEquals(distinctPacks(play(pickOne, 3), 0, 2), 2);
    }
}
