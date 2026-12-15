package forge.screens.limited;

import forge.Forge;
import forge.deck.FDeckEditor;
import forge.gamemodes.limited.BoosterDraft;
import forge.gamemodes.limited.setup.DraftSetupController;
import forge.gamemodes.limited.setup.PackPlanner;
import forge.gamemodes.limited.setup.PlannedDraft;
import forge.gamemodes.limited.setup.StaticSetCatalog;
import forge.gui.FThreads;
import forge.screens.LaunchScreen;
import forge.screens.home.NewGameMenu;
import forge.util.ThreadUtil;

import java.security.SecureRandom;
import java.util.Date;

/**
 * The Booster Draft setup screen of the adventure "classic" mode. The desktop screen has its own
 * Swing view (see CLAUDE.md); both are driven by the same {@link DraftSetupController}.
 */
public class NewDraftScreen extends LaunchScreen {
    private final DraftSetupPane pane = add(new DraftSetupPane(enabled -> setStartEnabled(enabled)));
    private final DraftSetupController controller;

    public NewDraftScreen() {
        super(null, NewGameMenu.getMenu());
        final SecureRandom seeds = new SecureRandom();
        controller = new DraftSetupController(pane, new StaticSetCatalog(), new PackPlanner(),
                ThreadUtil::invokeInGameThread, FThreads::invokeInEdtLater, Date::new, seeds::nextLong,
                NewDraftScreen::startDraft);
        pane.setController(controller);
        pane.refreshFromController();
    }

    @Override
    protected void doLayoutAboveBtnStart(final float startY, final float width, final float height) {
        pane.setBounds(0, startY, width, height - startY);
    }

    @Override
    protected void startMatch() {
        controller.onStart();
    }

    /** Opens the drafting screen for a validated plan; false if the draft could not be created. */
    private static boolean startDraft(final PlannedDraft plan) {
        final BoosterDraft draft;
        try {
            draft = BoosterDraft.createDraft(plan);
        } catch (final RuntimeException e) {
            e.printStackTrace();
            return false;
        }
        FThreads.invokeInEdtLater(() -> Forge.openScreen(new DraftingProcessScreen(draft, FDeckEditor.EditorConfigDraft)));
        return true;
    }

    private void setStartEnabled(final boolean enabled) {
        btnStart.setEnabled(enabled);
    }
}
