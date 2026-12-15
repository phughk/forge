package forge.gamemodes.limited.setup;

import forge.card.PickRule;

/**
 * One row after the cascade. {@code boosterName} is null for a cube row (the cube's own layout)
 * and for the generic layout.
 */
public record ResolvedRow(PackSource source, String boosterName, boolean generic, boolean boosterFellBack,
                          String fallbackNote, PickRule pick, boolean pickIsDefault, boolean sourceManual,
                          boolean boosterManual) {
}
