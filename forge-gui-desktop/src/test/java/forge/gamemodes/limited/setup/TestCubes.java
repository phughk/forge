package forge.gamemodes.limited.setup;

import forge.StaticData;
import forge.card.CardRarity;
import forge.deck.Deck;
import forge.gamemodes.limited.CustomLimited;
import forge.item.PaperCard;
import forge.util.storage.StorageBase;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Small cubes built in memory, so a test controls the exact pool. */
final class TestCubes {
    private TestCubes() { }

    private static List<PaperCard> cards(CardRarity rarity, int count, Set<String> skipNames) {
        List<PaperCard> found = new ArrayList<>();
        Set<String> names = new HashSet<>(skipNames);
        for (PaperCard card : StaticData.instance().getCommonCards().getAllCards()) {
            if (found.size() >= count) {
                break;
            }
            if ("M15".equals(card.getEdition()) && card.getRarity() == rarity && names.add(card.getName())) {
                found.add(card);
            }
        }
        if (found.size() < count) {
            throw new IllegalStateException("Not enough " + rarity + " cards in M15 for the test cube");
        }
        return found;
    }

    private static CustomLimited build(String name, String layout, boolean singleton, int players, Map<PaperCard, Integer> pool) {
        Deck deck = new Deck(name);
        for (Map.Entry<PaperCard, Integer> entry : pool.entrySet()) {
            deck.getMain().add(entry.getKey(), entry.getValue());
        }
        Map<String, Deck> decks = new HashMap<>();
        decks.put(name, deck);
        List<String> lines = List.of("Name:" + name, "DeckFile:" + name, "Singleton:" + singleton,
                "NumPacks:1", "NumPlayers:" + players, "Booster:" + layout);
        return CustomLimited.parse(lines, new StorageBase<>("test", null, decks));
    }

    /** 2 rares and 28 commons, layout {@code 14 Any, 1 Rare}: the rare slot must be drawn first. */
    static CustomLimited overlap() {
        Map<PaperCard, Integer> pool = new java.util.LinkedHashMap<>();
        for (PaperCard card : cards(CardRarity.Rare, 2, Set.of())) {
            pool.put(card, 1);
        }
        for (PaperCard card : cards(CardRarity.Common, 28, Set.of())) {
            pool.put(card, 1);
        }
        return build("Overlap", "14 Any, 1 Rare", true, 2, pool);
    }

    /** 12 commons, each listed twice, layout {@code 3 Any}. */
    static CustomLimited small(boolean singleton) {
        Map<PaperCard, Integer> pool = new java.util.LinkedHashMap<>();
        for (PaperCard card : cards(CardRarity.Common, 12, Set.of())) {
            pool.put(card, 2);
        }
        return build("Small", "3 Any", singleton, 8, pool);
    }

    /** Lightning Bolt in two printings plus two other cards, layout {@code 2 Any}. */
    static CustomLimited twoPrintings() {
        Map<PaperCard, Integer> pool = new java.util.LinkedHashMap<>();
        List<PaperCard> bolts = new ArrayList<>(StaticData.instance().getCommonCards().getAllCards("Lightning Bolt"));
        pool.put(bolts.get(0), 1);
        pool.put(bolts.get(1), 1);
        for (PaperCard card : cards(CardRarity.Common, 2, Set.of("Lightning Bolt"))) {
            pool.put(card, 1);
        }
        return build("TwoPrintings", "2 Any", true, 2, pool);
    }
}
