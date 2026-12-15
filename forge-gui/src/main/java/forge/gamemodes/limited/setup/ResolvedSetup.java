package forge.gamemodes.limited.setup;

import java.util.List;
import java.util.Map;

/** The immutable result of {@link DraftSetup#resolve()}. {@code landSet} is null when any set with basic lands will do. */
public record ResolvedSetup(int pod, boolean podIsDefault, List<ResolvedRow> rows, String landSet,
                            String rankingsFile, Map<String, StockMode> stock) {
}
