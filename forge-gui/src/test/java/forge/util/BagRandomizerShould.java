package forge.util;

import org.testng.annotations.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.testng.Assert.assertEquals;

public class BagRandomizerShould {
    private static List<Integer> draw(long seed, int count) {
        BagRandomizer<Integer> bag = new BagRandomizer<>(new Integer[] {1, 2, 3, 4, 5, 6, 7, 8}, new Random(seed));
        List<Integer> out = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            out.add(bag.getNextItem());
        }
        return out;
    }

    @Test
    public void repeatTheSameOrderForTheSameSeed() {
        assertEquals(draw(42, 24), draw(42, 24));
    }

    @Test
    public void returnEveryItemOnceBeforeAnyRepeats() {
        List<Integer> drawn = draw(7, 16);
        for (int start = 0; start < 16; start += 8) {
            Set<Integer> round = new HashSet<>(drawn.subList(start, start + 8));
            assertEquals(round.size(), 8);
        }
    }

    @Test
    public void acceptAnIterableWithASeed() {
        BagRandomizer<String> a = new BagRandomizer<>(List.of("a", "b", "c"), new Random(1));
        BagRandomizer<String> b = new BagRandomizer<>(List.of("a", "b", "c"), new Random(1));
        for (int i = 0; i < 6; i++) {
            assertEquals(a.getNextItem(), b.getNextItem());
        }
    }
}
