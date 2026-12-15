package forge.screens.home.sanctioned;

import java.security.SecureRandom;
import java.util.Date;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import javax.swing.JButton;
import javax.swing.SwingUtilities;

import forge.Singletons;
import forge.deck.DeckProxy;
import forge.game.GameType;
import forge.gamemodes.limited.LimitedMatch;
import forge.gui.SOverlayUtils;
import forge.gamemodes.limited.setup.PackPlanner;
import forge.gamemodes.limited.setup.PlannedDraft;
import forge.gamemodes.limited.setup.StaticSetCatalog;
import forge.gamemodes.limited.setup.WinstonSetupController;
import forge.gamemodes.limited.winston.WinstonSession;
import forge.gui.UiCommand;
import forge.util.Localizer;
import forge.gui.framework.FScreen;
import forge.gui.framework.ICDoc;
import forge.itemmanager.ItemManagerConfig;
import forge.model.FModel;
import forge.screens.deckeditor.CDeckEditorUI;
import forge.screens.deckeditor.controllers.CEditorWinstonProcess;
import forge.toolbox.FOptionPane;

/**
 * Controls the draft submenu in the home UI.
 *
 * <br><br><i>(C at beginning of class name denotes a control class.)</i>
 *
 */
@SuppressWarnings("serial")
public enum CSubmenuWinston implements ICDoc {
    /** */
    SINGLETON_INSTANCE;

    private WinstonSetupController setupPanel;

    private final UiCommand cmdDeckSelect = () -> VSubmenuWinston.SINGLETON_INSTANCE.getBtnStart().setEnabled(true);

    @Override
    public void register() {
    }

    /* (non-Javadoc)
     * @see forge.gui.control.home.IControlSubmenu#update()
     */
    @Override
    public void initialize() {
        final VSubmenuWinston view = VSubmenuWinston.SINGLETON_INSTANCE;

        view.getLstDecks().setSelectCommand(cmdDeckSelect);

        setupPanel = new WinstonSetupController(view.getPnlSetup(), new StaticSetCatalog(), new PackPlanner(),
                CSubmenuWinston::runOnWorker, SwingUtilities::invokeLater, Date::new,
                () -> System.nanoTime() ^ new SecureRandom().nextLong(), CSubmenuWinston::startDraft);
        view.getPnlSetup().setController(setupPanel);

        view.getBtnStart().addActionListener(e -> startGame(GameType.Winston));
    }

    /* (non-Javadoc)
     * @see forge.gui.control.home.IControlSubmenu#update()
     */
    @Override
    public void update() {
        final VSubmenuWinston view = VSubmenuWinston.SINGLETON_INSTANCE;
        final JButton btnStart = view.getBtnStart();

        view.getLstDecks().setPool(DeckProxy.getWinstonDecks(FModel.getDecks().getWinston()));
        view.getLstDecks().setup(ItemManagerConfig.WINSTON_DECKS);

        if (!view.getLstDecks().getPool().isEmpty()) {
            btnStart.setEnabled(true);
        }

        SwingUtilities.invokeLater(() -> {
            if (btnStart.isEnabled()) {
                view.getBtnStart().requestFocusInWindow();
            } else {
                view.getPnlSetup().getBtnStartDraft().requestFocusInWindow();
            }
        });
    }

    private void startGame(final GameType gameType) {
        final DeckProxy humanDeck = VSubmenuWinston.SINGLETON_INSTANCE.getLstDecks().getSelectedItem();

        if (humanDeck == null) {
            FOptionPane.showErrorDialog("No deck selected for human.\n(You may need to build a new deck)", "No Deck");
            return;
        }

        final LimitedMatch limitedMatch = FModel.getLimitedMatch();
        final String errorMessage = limitedMatch.getDeckProblem(gameType, humanDeck.getDeck());
        if (null != errorMessage) {
            FOptionPane.showErrorDialog("Your deck " + errorMessage + " Please edit or choose a different deck.", "Invalid Deck");
            return;
        }

        SwingUtilities.invokeLater(() -> {
            SOverlayUtils.startGameOverlay();
            SOverlayUtils.showOverlay();
        });

        limitedMatch.startMatch(gameType, humanDeck.getDeck(), limitedMatch.getAiDecks(gameType, humanDeck.getDeck()));

        SwingUtilities.invokeLater(SOverlayUtils::hideOverlay);
    }

    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(task -> {
        final Thread thread = new Thread(task, "winston-setup");
        thread.setDaemon(true);
        return thread;
    });

    private static void runOnWorker(final Runnable task) {
        WORKER.execute(task);
    }

    /** Opens the Winston screen for a validated plan; false if the draft could not be created. */
    private static boolean startDraft(final PlannedDraft plan) {
        final CEditorWinstonProcess editor = new CEditorWinstonProcess(CDeckEditorUI.SINGLETON_INSTANCE.getCDetailPicture());
        final WinstonSession session;
        try {
            final Localizer localizer = Localizer.getInstance();
            session = WinstonSession.create(plan, editor, SwingUtilities::invokeLater,
                    (key, args) -> localizer.getMessage(key, args),
                    System.nanoTime() ^ new SecureRandom().nextLong(), WinstonSession.DEFAULT_PAUSE_MILLIS);
        } catch (final RuntimeException e) {
            e.printStackTrace();
            return false;
        }
        editor.showGui(session);

        Singletons.getControl().setCurrentScreen(FScreen.DRAFTING_PROCESS);
        CDeckEditorUI.SINGLETON_INSTANCE.setEditorController(editor);
        return true;
    }
}
