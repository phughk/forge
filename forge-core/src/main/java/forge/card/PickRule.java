package forge.card;

import java.util.Objects;

/**
 * How many cards a seat takes each time a pack reaches it: {@code first} on pass 0 (the pack the
 * seat opened itself in the round) and {@code later} on every later pass. Both are 1 to 4.
 */
public final class PickRule {
    public static final int MAX_PICKS = 4;

    private static final PickRule[] CONSTANTS = new PickRule[MAX_PICKS + 1];
    static {
        for (int n = 1; n <= MAX_PICKS; n++) {
            CONSTANTS[n] = new PickRule(n, n);
        }
    }

    /** Double Masters: two cards from the first pack, then one per pass. */
    public static final PickRule FIRST_PICK = new PickRule(2, 1);

    private final int first;
    private final int later;

    private PickRule(int first, int later) {
        this.first = first;
        this.later = later;
    }

    /** {@code n} cards on every pass, for n from 1 to 4. */
    public static PickRule of(int n) {
        if (n < 1 || n > MAX_PICKS) {
            throw new IllegalArgumentException("Picks per pass must be 1 to " + MAX_PICKS + ": " + n);
        }
        return CONSTANTS[n];
    }

    /** Converts the edition-file vocabulary; a null rule means {@code NEVER}. */
    public static PickRule fromLegacy(DraftOptions.DoublePick rule, int podSize) {
        if (rule == null) {
            return of(1);
        }
        switch (rule.resolve(podSize)) {
            case ALWAYS:
                return of(2);
            case FIRST_PICK:
                return FIRST_PICK;
            default:
                return of(1);
        }
    }

    /** @param passIndex zero-based: pass 0 is the pack the seat opened itself in the round */
    public int picksForPass(int passIndex) {
        return passIndex <= 0 ? first : later;
    }

    public int maxPerPass() {
        return Math.max(first, later);
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof PickRule that && first == that.first && later == that.later;
    }

    @Override
    public int hashCode() {
        return Objects.hash(first, later);
    }

    @Override
    public String toString() {
        return first == later ? String.valueOf(first) : first + "," + later;
    }
}
