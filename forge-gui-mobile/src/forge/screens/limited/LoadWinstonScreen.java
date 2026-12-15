package forge.screens.limited;

import com.badlogic.gdx.utils.Align;

import forge.Forge;
import forge.assets.FSkinFont;
import forge.deck.Deck;
import forge.deck.DeckProxy;
import forge.deck.FDeckChooser;
import forge.deck.FDeckEditor;
import forge.game.GameType;
import forge.gamemodes.limited.LimitedMatch;
import forge.gui.FThreads;
import forge.itemmanager.DeckManager;
import forge.itemmanager.ItemManagerConfig;
import forge.itemmanager.filters.ItemFilter;
import forge.model.FModel;
import forge.screens.LaunchScreen;
import forge.screens.LoadingOverlay;
import forge.screens.home.LoadGameMenu;
import forge.toolbox.FLabel;
import forge.toolbox.FOptionPane;
import forge.gui.util.SGuiChoose;

import java.util.List;

/** Loads a saved Winston draft: edit its deck, or play the gauntlet against the decks the AI seats built. */
public class LoadWinstonScreen extends LaunchScreen {
    private final DeckManager lstDecks = add(new DeckManager(GameType.Winston));
    private final FLabel lblTip = add(new FLabel.Builder()
            .text(Forge.getLocalizer().getMessage("lblDoubleTapToEditDeck"))
            .textColor(FLabel.getInlineLabelColor())
            .align(Align.center).font(FSkinFont.get(12)).build());

    public LoadWinstonScreen() {
        super(null, LoadGameMenu.getMenu());
        lstDecks.setup(ItemManagerConfig.WINSTON_DECKS);
        lstDecks.setItemActivateHandler(event -> editSelectedDeck());
    }

    @Override
    public void onActivate() {
        lstDecks.setPool(DeckProxy.getWinstonDecks(FModel.getDecks().getWinston()));
    }

    private void editSelectedDeck() {
        final DeckProxy deck = lstDecks.getSelectedItem();
        if (deck == null) { return; }
        Forge.openScreen(new FDeckEditor(FDeckEditor.EditorConfigWinston, deck));
    }

    @Override
    protected void doLayoutAboveBtnStart(final float startY, final float width, final float height) {
        final float x = ItemFilter.PADDING;
        final float w = width - 2 * x;
        final float labelHeight = lblTip.getAutoSizeBounds().height;
        final float listHeight = height - labelHeight - startY - FDeckChooser.PADDING;
        lstDecks.setBounds(x, startY, w, listHeight);
        lblTip.setBounds(x, startY + listHeight + FDeckChooser.PADDING, w, labelHeight);
    }

    @Override
    protected void startMatch() {
        FThreads.invokeInBackgroundThread(() -> {
            final DeckProxy humanDeck = lstDecks.getSelectedItem();
            if (humanDeck == null) {
                FThreads.invokeInEdtLater(() -> FOptionPane.showErrorDialog(
                        Forge.getLocalizer().getMessage("lblYouMustSelectExistingDeck"),
                        Forge.getLocalizer().getMessage("lblNoDeck")));
                return;
            }
            final LimitedMatch limitedMatch = FModel.getLimitedMatch();
            final List<Deck> aiDecks = limitedMatch.getAiDecks(GameType.Winston, humanDeck.getDeck());
            if (aiDecks.isEmpty()) {
                return;
            }
            final Integer choice = SGuiChoose.getInteger(
                    Forge.getLocalizer().getMessage("lblHowManyOpponents"), 1, aiDecks.size());
            if (choice == null) {
                return; // Cancel was pressed
            }
            FThreads.invokeInEdtLater(() -> {
                final String problem = limitedMatch.getDeckProblem(GameType.Winston, humanDeck.getDeck());
                if (problem != null) {
                    FOptionPane.showErrorDialog(
                            Forge.getLocalizer().getMessage("lblInvalidDeckDesc").replace("%n", problem),
                            Forge.getLocalizer().getMessage("lblInvalidDeck"));
                    return;
                }
                LoadingOverlay.show(Forge.getLocalizer().getMessage("lblLoadingNewGame"), true,
                        () -> limitedMatch.launchGauntlet(GameType.Winston, humanDeck.getDeck(), choice));
            });
        });
    }
}
