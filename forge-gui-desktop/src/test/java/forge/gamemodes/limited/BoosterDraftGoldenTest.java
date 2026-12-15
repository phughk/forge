package forge.gamemodes.limited;

import forge.card.CardEdition;
import forge.deck.DeckSection;
import forge.item.PaperCard;
import forge.item.SealedTemplate;
import forge.item.generation.UnOpenedProduct;
import forge.model.FModel;
import forge.net.TestUtils;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

import forge.deck.CardPool;

import static org.testng.Assert.assertEquals;

/**
 * Baseline of the old draft path: pack sizes and the sequence of pack sizes the human seat is
 * offered over the first picks of round 1. Built without dialogs, the way the static factories
 * build a draft, so the same test runs before and after the pick-loop change.
 */
public class BoosterDraftGoldenTest {

    @BeforeClass
    public void init() {
        TestUtils.ensureFModelInitialized();
    }

    private static BoosterDraft build(String code, int packs, int pod) {
        BoosterDraft draft = new BoosterDraft(LimitedPoolType.Block, pod);
        SealedTemplate template = FModel.getMagicDb().getBoosters().get(code);
        for (int i = 0; i < packs; i++) {
            draft.product.add(new UnOpenedProduct(template));
        }
        CardEdition edition = FModel.getMagicDb().getEditions().get(code);
        draft.setDoublePick(edition.getDraftOptions().getDoublePick());
        draft.initializeBoosters();
        return draft;
    }

    /** Sizes of the pack offered at each of the first {@code picks} picks of round 1. */
    private static List<Integer> offeredSizes(BoosterDraft draft, int picks) {
        List<Integer> sizes = new ArrayList<>();
        for (int i = 0; i < picks; i++) {
            CardPool pool = draft.nextChoice();
            sizes.add(pool.countAll());
            PaperCard first = pool.toFlatList().get(0);
            draft.setChoice(first, DeckSection.Sideboard);
        }
        return sizes;
    }

    private static int packSize(String code) {
        SealedTemplate template = FModel.getMagicDb().getBoosters().get(code);
        return new UnOpenedProduct(template).get().size();
    }

    /** Prints how long the old path takes to open the default three rounds, for the pull request. */
    @Test
    public void timeTheOldPathBuild() {
        for (int run = 0; run < 3; run++) {
            long start = System.nanoTime();
            build("TRK", 3, 8);
            System.out.println("[TIMING] old path TRK 3 packs x pod 8: " + (System.nanoTime() - start) / 1_000_000 + " ms");
        }
    }

    @Test
    public void packSizes() {
        assertEquals(packSize("TRK"), 14);
        assertEquals(packSize("2XM"), 15);
    }

    @Test
    public void pickOneSequence() {
        // Star Trek has no DoublePick: one card per pass, packs shrink by one each pick at pod 8.
        assertEquals(offeredSizes(build("TRK", 3, 8), 8), List.of(14, 13, 12, 11, 10, 9, 8, 7));
    }

    @Test
    public void firstPickSequence() {
        // Double Masters: the first pick of each pack is a double, later passes are single.
        assertEquals(offeredSizes(build("2XM", 3, 8), 8), List.of(15, 14, 13, 12, 11, 10, 9, 8));
    }

    @Test
    public void whenPodSizeIsFourSequence() {
        // Spider-Man: pick-2 on every pass at pod 4, pick-1 otherwise.
        assertEquals(offeredSizes(build("SPM", 3, 4), 8), List.of(14, 13, 12, 11, 10, 9, 8, 7));
        assertEquals(offeredSizes(build("SPM", 3, 8), 4), List.of(14, 13, 12, 11));
    }

    /** Run by hand on the unchanged code: writes the fixture used by BoosterTypeTest. */
    @Test(enabled = false)
    public void writeDraftableEditions() throws Exception {
        TreeSet<String> codes = new TreeSet<>();
        for (CardEdition edition : FModel.getMagicDb().getEditions()) {
            if (edition.hasBoosterTemplate()) {
                codes.add(edition.getCode());
            }
        }
        File out = new File("src/test/resources/forge/card/draftable-editions.txt");
        out.getParentFile().mkdirs();
        Files.write(out.toPath(), (String.join("\n", codes) + "\n").getBytes(StandardCharsets.UTF_8));
    }
}
