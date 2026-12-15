package forge.gamemodes.limited.setup;

import java.util.List;

/** What {@link DraftSetupController} needs from a view. Nothing here depends on Swing, so tests use a fake. */
public interface DraftSetupView {
    /** The state of the Start draft button. */
    enum StartState { IDLE, BUILDING, PROBLEMS, WARNINGS, STARTED }

    /** @param boosterOptions the booster names each row may choose, in row order (empty for a cube row) */
    void showRows(List<ResolvedRow> rows, List<List<String>> boosterOptions);

    void showPod(int pod, boolean manual);

    /** Advisory arithmetic for a stock cube: the draft needs {@code needed} cards, the cube lists {@code has}. */
    record Estimate(String cube, int needed, int has) { }

    /** @param packs how many packs the draft opens; the view words the total line */
    void showTotals(int packs, List<Estimate> estimates);

    void showNote(String note);

    void showProblems(List<Problem> problems);

    void showState(StartState state);

    void setEditable(boolean editable);

    void setChoices(List<String> setCodes, List<String> cubeNames, List<String> blockNames);

    /** Whether rows show their pick count. Winston has no picks, so its controller turns them off. */
    default void setPicksVisible(boolean visible) {
    }
}
