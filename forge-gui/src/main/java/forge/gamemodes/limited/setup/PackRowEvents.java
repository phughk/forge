package forge.gamemodes.limited.setup;

/**
 * What a setup panel can tell its controller about the pack rows and the pod. The booster draft
 * and the Winston draft controllers both implement it, so the row widgets call one interface.
 */
public interface PackRowEvents {
    void onSourceChosen(int row, PackSource source);

    void onBoosterChosen(int row, BoosterChoice choice);

    void onAddRow();

    void onRemoveRow(int row);

    void onFollowAbove(int row, PackRows.FieldKind kind);

    void onFill(String kind);

    void onFillBlock(String block);

    void onImportCube(String cube);

    void onRerollAll();

    void onShowAll(boolean showAll);

    void onPodChosen(int players);

    void onStart();
}
