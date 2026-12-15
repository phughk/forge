package forge.card;

import forge.item.SealedTemplate;
import forge.item.SealedTemplateWithSlots;
import forge.item.generation.BoosterGenerator;
import forge.localinstance.properties.ForgeConstants;
import forge.model.FModel;
import forge.net.TestUtils;
import forge.StaticData;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertNotNull;
import static org.testng.Assert.assertNull;
import static org.testng.Assert.assertTrue;

public class BoosterTypeTest {
    /** Editions that carry a BoosterType= line: code to the name in the line. */
    private final Map<String, String> labelled = new TreeMap<>();
    private CardEdition.Collection editions;

    @BeforeClass
    public void init() throws IOException {
        TestUtils.ensureFModelInitialized();
        editions = FModel.getMagicDb().getEditions();
        File[] files = new File(ForgeConstants.EDITIONS_DIR).listFiles((dir, name) -> name.endsWith(".txt"));
        assertNotNull(files);
        for (File file : files) {
            String code = null;
            String type = null;
            for (String line : Files.readAllLines(file.toPath(), StandardCharsets.UTF_8)) {
                if (line.startsWith("Code=")) {
                    code = line.substring("Code=".length()).trim();
                } else if (line.startsWith("BoosterType=")) {
                    type = line.substring("BoosterType=".length()).trim();
                }
            }
            if (type != null) {
                labelled.put(code, type);
            }
        }
    }

    private static List<String> fixtureCodes() throws IOException {
        File fixture = new File("src/test/resources/forge/card/draftable-editions.txt");
        List<String> codes = new ArrayList<>();
        for (String line : Files.readAllLines(fixture.toPath(), StandardCharsets.UTF_8)) {
            if (!line.isBlank()) {
                codes.add(line.trim());
            }
        }
        return codes;
    }

    private static Date date(String text) throws ParseException {
        return new SimpleDateFormat("yyyy-MM-dd").parse(text);
    }

    @Test
    public void everyDraftableEditionStillHasATemplateAndResolvesByPlainCode() throws IOException {
        for (String code : fixtureCodes()) {
            CardEdition edition = editions.get(code);
            assertNotNull(edition, code);
            assertTrue(edition.hasBoosterTemplate(), code + " lost its draftable template");
            assertNotNull(FModel.getMagicDb().getBoosters().get(code), code + " does not resolve by its plain code");
        }
    }

    @Test
    public void everyLabelledFileExposesATemplateUnderItsName() {
        assertFalse(labelled.isEmpty());
        for (Map.Entry<String, String> entry : labelled.entrySet()) {
            CardEdition edition = editions.get(entry.getKey());
            SealedTemplate template = edition.getBoosterTemplate(entry.getValue());
            assertNotNull(template, entry.getKey() + " has no template named " + entry.getValue());
            assertTrue(edition.hasBoosterTemplate(), entry.getKey());
            assertTrue(FModel.getMagicDb().getBoosters().contains(entry.getKey() + entry.getValue()),
                    entry.getKey() + " is not registered under code plus name");
            if (entry.getValue().equals("Play")) {
                assertEquals(template.getNumberOfCardsExpected(), 14, entry.getKey());
            }
        }
    }

    @Test
    public void starTrekIsAPlayBooster() {
        CardEdition trk = editions.get("TRK");
        assertNull(trk.getBoosterTemplate("Draft"));
        assertNotNull(trk.getBoosterTemplate("Play"));
        assertEquals(trk.getBoosterTemplate(), trk.getBoosterTemplate("Play"));
        assertNotNull(FModel.getMagicDb().getBoosters().get("TRK"));
        assertNotNull(FModel.getMagicDb().getBoosters().get("TRKPlay"));
        assertEquals(trk.getAvailableBoosterTypes(), Set.of("Play"));
    }

    @Test
    public void iteratingTheRegistryReturnsEachTemplateOnce() {
        Set<SealedTemplate> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        for (SealedTemplate template : FModel.getMagicDb().getBoosters()) {
            assertTrue(seen.add(template), "template listed twice: " + template.getEdition());
        }
    }

    private void checkNewest(String today) throws ParseException {
        Date date = date(today);
        CardEdition newest = editions.getNewestBoosterSet(date);
        assertNotNull(newest);
        assertTrue(newest.getType() == CardEdition.Type.CORE || newest.getType() == CardEdition.Type.EXPANSION);
        assertFalse(newest.getDate().after(date));
        assertTrue(newest.hasBoosterTemplate());
        for (CardEdition other : editions) {
            boolean qualifies = (other.getType() == CardEdition.Type.CORE || other.getType() == CardEdition.Type.EXPANSION)
                    && other.hasBoosterTemplate() && other.getDate() != null && !other.getDate().after(date);
            assertFalse(qualifies && other.getDate().after(newest.getDate()), other.getCode() + " is newer than " + newest.getCode());
        }
    }

    @Test
    public void newestBoosterSetFollowsTheDate() throws ParseException {
        checkNewest("2026-12-14");
        checkNewest("2026-11-12");
        assertEquals(editions.getNewestBoosterSet(date("2026-12-14")).getCode(), "TRK");
        assertTrue(!"TRK".equals(editions.getNewestBoosterSet(date("2026-11-12")).getCode()));
    }

    @Test
    public void noUnlabelledEditionLooksLikeAPlayBooster() {
        for (CardEdition edition : editions) {
            SealedTemplate template = edition.getBoosterTemplate();
            if (template == null || labelled.containsKey(edition.getCode())) {
                continue;
            }
            // 14 cards with a Wildcard slot is the Play shape; it must carry a BoosterType= line.
            if (template.hasSlot("Wildcard") && template.getNumberOfCardsExpected() == 14) {
                throw new AssertionError(edition.getCode() + " looks like a Play booster but has no BoosterType= line");
            }
        }
    }

    @Test
    public void everyUsedSlotIsDeclaredWithASection() {
        for (Map.Entry<String, String> entry : labelled.entrySet()) {
            SealedTemplate template = editions.get(entry.getKey()).getBoosterTemplate(entry.getValue());
            if (template instanceof SealedTemplateWithSlots slotted) {
                Set<String> declared = slotted.getNamedSlots().keySet();
                for (var slot : template.getSlots()) {
                    String name = slot.getLeft().trim();
                    if (name.endsWith("+")) {
                        name = name.substring(0, name.length() - 1);
                    }
                    assertTrue(declared.contains(name), entry.getKey() + " uses undeclared slot " + name);
                }
            } else {
                for (var slot : template.getSlots()) {
                    String spec = slot.getLeft();
                    assertTrue(spec.contains("fromSheet") || spec.contains("fromsheet") || spec.matches("[A-Za-z0-9 ]+"),
                            entry.getKey() + " has an unexpected slot " + spec);
                    int open = spec.indexOf('"');
                    if (open >= 0) {
                        String sheet = spec.substring(open + 1, spec.indexOf('"', open + 1));
                        assertNotNull(StaticData.instance().getPrintSheets().get(sheet), entry.getKey() + " sheet " + sheet);
                    }
                }
            }
        }
    }

    @Test
    public void onePackOpensForEachLabelledSetThroughItsPlainCode() {
        for (String code : labelled.keySet()) {
            SealedTemplate template = FModel.getMagicDb().getBoosters().get(code);
            assertNotNull(template, code);
            assertFalse(BoosterGenerator.getBoosterPack(template).isEmpty(), code);
        }
    }
}
