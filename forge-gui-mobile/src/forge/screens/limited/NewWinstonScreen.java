package forge.screens.limited;

import forge.Forge;
import forge.gamemodes.limited.setup.PackPlanner;
import forge.gamemodes.limited.setup.PlannedDraft;
import forge.gamemodes.limited.setup.StaticSetCatalog;
import forge.gamemodes.limited.setup.WinstonSetupController;
import forge.gui.FThreads;
import forge.screens.LaunchScreen;
import forge.screens.home.NewGameMenu;
import forge.util.ThreadUtil;

import java.security.SecureRandom;
import java.util.Date;

/**
 * The Winston setup screen of the adventure "classic" mode. It uses the same setup pane as the Booster
 * Draft with the picks column hidden, and a {@link WinstonSetupController} of its own.
 */
public class NewWinstonScreen extends LaunchScreen {
    private final DraftSetupPane pane = add(new DraftSetupPane(enabled -> btnStart.setEnabled(enabled)));
    private final WinstonSetupController controller;

    public NewWinstonScreen() {
        super(null, NewGameMenu.getMenu());
        final SecureRandom seeds = new SecureRandom();
        controller = new WinstonSetupController(pane, new StaticSetCatalog(), new PackPlanner(),
                ThreadUtil::invokeInGameThread, FThreads::invokeInEdtLater, Date::new, seeds::nextLong,
                NewWinstonScreen::startDraft);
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

    /** Opens the Winston screen for a validated plan; false if the draft could not be created. */
    private static boolean startDraft(final PlannedDraft plan) {
        final WinstonDraftScreen screen;
        try {
            screen = new WinstonDraftScreen(plan, new SecureRandom().nextLong());
        } catch (final RuntimeException e) {
            e.printStackTrace();
            return false;
        }
        FThreads.invokeInEdtLater(() -> Forge.openScreen(screen));
        return true;
    }
}
