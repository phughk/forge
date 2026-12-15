/*
 * Forge: Play Magic: the Gathering.
 * Copyright (C) 2011  Forge Team
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package forge.screens.deckeditor.controllers;

import java.util.List;
import java.util.Map.Entry;

import javax.swing.SwingUtilities;

import forge.Singletons;
import forge.deck.Deck;
import forge.deck.DeckGroup;
import forge.game.GameType;
import forge.gamemodes.limited.winston.WinstonDraftController;
import forge.gamemodes.limited.winston.WinstonDraftView;
import forge.gamemodes.limited.winston.WinstonSession;
import forge.gui.UiCommand;
import forge.gui.framework.DragCell;
import forge.gui.framework.FScreen;
import forge.item.PaperCard;
import forge.itemmanager.CardManager;
import forge.itemmanager.ItemManagerConfig;
import forge.model.FModel;
import forge.screens.deckeditor.CDeckEditorUI;
import forge.screens.deckeditor.views.VAllDecks;
import forge.screens.deckeditor.views.VCardCatalog;
import forge.screens.deckeditor.views.VCurrentDeck;
import forge.screens.deckeditor.views.VDeckgen;
import forge.screens.deckeditor.views.VWinstonPiles;
import forge.screens.home.sanctioned.CSubmenuWinston;
import forge.screens.match.controllers.CDetailPicture;
import forge.toolbox.FOptionPane;
import forge.util.ItemPool;
import forge.util.Localizer;

/**
 * The Winston draft screen. The card list shows the pile being evaluated, a pile panel above it shows
 * the three piles and the deck as counts, and the player's picks fill the lower list. The rules and
 * the AI seats live in {@link WinstonSession}; this class only draws what its controller reports.
 *
 * <br><br><i>(C at beginning of class name denotes a control class.)</i>
 */
public class CEditorWinstonProcess extends ACEditorBase<PaperCard, DeckGroup> implements WinstonDraftView {
    private WinstonSession session;
    private WinstonDraftController controller;
    private VWinstonPiles pnlPiles;
    private boolean started;
    private boolean saved;

    private DragCell allDecksParent = null;
    private DragCell deckGenParent = null;

    //========== Constructor

    @SuppressWarnings("serial")
    public CEditorWinstonProcess(final CDetailPicture cDetailPicture0) {
        super(FScreen.DRAFTING_PROCESS, cDetailPicture0, GameType.Winston);

        final CardManager catalogManager = new CardManager(cDetailPicture0, false, false, true);
        final CardManager deckManager = new CardManager(cDetailPicture0, false, false, true);

        //hide filters and options panel so more of the pile is visible by default
        catalogManager.setHideViewOptions(1, true);

        deckManager.setCaption("Draft Picks");

        catalogManager.setAlwaysNonUnique(true);
        deckManager.setAlwaysNonUnique(true);

        this.setCatalogManager(catalogManager);
        this.setDeckManager(deckManager);

        getBtnAddBasicLands().setCommand((UiCommand) () -> CEditorLimited.addBasicLands(CEditorWinstonProcess.this));
    }

    /** Starts listening to a draft. The first events are sent when the screen is first shown. */
    public final void showGui(final WinstonSession winston) {
        this.session = winston;
        this.controller = winston.controller();
        this.pnlPiles = new VWinstonPiles(controller::onTake, controller::onPass);
    }

    //========== WinstonDraftView (always called on the Swing thread)

    @Override
    public void showPiles(final List<PileInfo> piles) {
        pnlPiles.setPiles(piles);
        for (final PileInfo pile : piles) {
            if (pile.evaluated() && pile.cards() != null) {
                this.getCatalogManager().setCaption(
                        Localizer.getInstance().getMessage("lblWinstonPileCount", pile.index() + 1, pile.size()));
                this.getCatalogManager().setPool(ItemPool.createFrom(pile.cards(), PaperCard.class), true);
            }
        }
    }

    @Override
    public void showDeck(final int cardsLeft) {
        pnlPiles.setDeck(cardsLeft);
    }

    @Override
    public void showStatus(final String status) {
        pnlPiles.setStatus(status);
    }

    @Override
    public void showLogLine(final String line) {
        pnlPiles.addLogLine(line);
    }

    @Override
    public void flashPile(final int pile, final boolean taken) {
        pnlPiles.flash(pile, taken);
    }

    @Override
    public void showPool(final List<PaperCard> pool) {
        this.getDeckManager().setPool(ItemPool.createFrom(pool, PaperCard.class), true);
    }

    @Override
    public void setActionsEnabled(final boolean enabled) {
        pnlPiles.setActionsEnabled(enabled);
    }

    @Override
    public void showFinished() {
        this.saveDraft();
    }

    //========== Overridden from ACEditorBase

    @Override
    protected void onAddItems(final Iterable<Entry<PaperCard, Integer>> items, final boolean toAlternate) {
        // Cards move only through the Take and Pass buttons.
    }

    @Override
    protected void onRemoveItems(final Iterable<Entry<PaperCard, Integer>> items, final boolean toAlternate) {
    }

    @Override
    protected void buildAddContextMenu(final EditorContextMenuBuilder cmb) {
        // no valid add options
    }

    @Override
    protected void buildRemoveContextMenu(final EditorContextMenuBuilder cmb) {
        // no valid remove options
    }

    @Override
    protected CardLimit getCardLimit() {
        return CardLimit.None;
    }

    @Override
    public DeckController<DeckGroup> getDeckController() {
        return null;
    }

    @Override
    public void resetTables() {
    }

    @Override
    public void update() {
        this.getCatalogManager().setup(ItemManagerConfig.DRAFT_PACK);
        this.getDeckManager().setup(ItemManagerConfig.DRAFT_POOL);

        this.getBtnAdd().setVisible(false);
        this.getBtnAdd4().setVisible(false);
        this.getBtnRemove().setVisible(false);
        this.getBtnRemove4().setVisible(false);

        VCardCatalog.SINGLETON_INSTANCE.setExtra(pnlPiles);

        deckGenParent = removeTab(VDeckgen.SINGLETON_INSTANCE);
        allDecksParent = removeTab(VAllDecks.SINGLETON_INSTANCE);

        if (!started) {
            started = true;
            session.start();
        }
    }

    @Override
    public boolean canSwitchAway(final boolean isClosing) {
        if (isClosing && !saved) {
            final String userPrompt =
                    "This will end the current draft and you will not be able to resume.\n\n" +
                            "Leave anyway?";
            if (!FOptionPane.showConfirmDialog(userPrompt, "Leave Draft?", "Leave", "Cancel", false)) {
                return false;
            }
            session.close();
        }
        return true;
    }

    @Override
    public void resetUIChanges() {
        this.getBtnAdd().setVisible(true);
        this.getBtnAdd4().setVisible(true);
        this.getBtnRemove().setVisible(true);
        this.getBtnRemove4().setVisible(true);

        VCardCatalog.SINGLETON_INSTANCE.setExtra(null);
        VCurrentDeck.SINGLETON_INSTANCE.getPnlHeader().setVisible(true);

        if (deckGenParent != null) {
            deckGenParent.addDoc(VDeckgen.SINGLETON_INSTANCE);
        }
        if (allDecksParent != null) {
            allDecksParent.addDoc(VAllDecks.SINGLETON_INSTANCE);
        }

        getCatalogManager().setAllowMultipleSelections(true);
    }

    //========== Saving

    private void saveDraft() {
        String s = FOptionPane.showInputDialog("Save this draft as:", "Save Draft", FOptionPane.QUESTION_ICON);

        // Cancel button will be null; OK will return string.
        // Must check for null value first, then string length.
        // Recurse, if either null or empty string.
        if (s == null || s.isEmpty()) {
            saveDraft();
            return;
        }

        // Check for overwrite case
        for (final DeckGroup d : FModel.getDecks().getWinston()) {
            if (s.equalsIgnoreCase(d.getName())) {
                if (!FOptionPane.showConfirmDialog(
                        "There is already a deck named '" + s + "'. Overwrite?",
                        "Overwrite Deck?", false)) {
                    // If no overwrite, recurse.
                    saveDraft();
                    return;
                }
                break;
            }
        }

        saved = true;
        session.close();

        // One deck for the human and one built deck for every other seat. Basic lands are added in the
        // deck editor, which offers any number in any style.
        final Deck human = controller.humanDeck(s);
        final DeckGroup finishedDraft = controller.finishedGroup(s, human);

        FModel.getDecks().getWinston().add(finishedDraft);
        CSubmenuWinston.SINGLETON_INSTANCE.update();
        FScreen.DRAFTING_PROCESS.close();

        //open draft pool in Draft Deck Editor right away
        Singletons.getControl().setCurrentScreen(FScreen.DECK_EDITOR_DRAFT);
        CDeckEditorUI.SINGLETON_INSTANCE.setEditorController(new CEditorLimited<>(FModel.getDecks().getWinston(), DeckGroup::new, FScreen.DECK_EDITOR_DRAFT, getCDetailPicture()));
        CDeckEditorUI.SINGLETON_INSTANCE.getCurrentEditorController().getDeckController().load(null, s);
    }

    /** The Swing thread, for the session's view calls. */
    public static void onSwingThread(final Runnable task) {
        SwingUtilities.invokeLater(task);
    }
}
