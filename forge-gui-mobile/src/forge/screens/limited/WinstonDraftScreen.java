package forge.screens.limited;

import com.badlogic.gdx.utils.Align;

import com.badlogic.gdx.graphics.Color;

import forge.Forge;
import forge.Graphics;
import forge.toolbox.FDisplayObject;
import forge.assets.FSkinFont;
import forge.deck.Deck;
import forge.deck.DeckGroup;
import forge.deck.FDeckEditor;
import forge.gamemodes.limited.setup.PlannedDraft;
import forge.gamemodes.limited.winston.WinstonDraftController;
import forge.gamemodes.limited.winston.WinstonDraftView;
import forge.gamemodes.limited.winston.WinstonSession;
import forge.gui.FThreads;
import forge.item.PaperCard;
import forge.itemmanager.CardManager;
import forge.itemmanager.ItemManagerConfig;
import forge.model.FModel;
import forge.screens.FScreen;
import forge.toolbox.FLabel;
import forge.toolbox.FOptionPane;
import forge.util.ItemPool;
import forge.util.Utils;

import java.util.List;
import java.util.function.Consumer;

/**
 * The Winston draft table of the adventure "classic" mode. The pile in front of the player is a card
 * list; the other piles and the deck are counts, because in Winston only the pile being evaluated is
 * face up. The pile being evaluated is marked by a highlight and by "Evaluating pile N", so colour is
 * not the only cue. The rules and the AI seats run in a {@link WinstonSession}.
 */
public class WinstonDraftScreen extends FScreen implements WinstonDraftView {
    private static final float PADDING = Utils.scale(5);
    private static final long FLASH_MILLIS = 600;

    private final float controlHeight = Utils.AVG_FINGER_HEIGHT * 0.7f;
    private final FSkinFont font = FSkinFont.get(12);

    private WinstonSession session;
    private final WinstonDraftController controller;

    private final FLabel[] pileTiles = new FLabel[3];
    private final FLabel deckTile = add(new FLabel.Builder().font(font).align(Align.center).opaque().build());
    private final FLabel lblStatus = add(new FLabel.Builder().font(FSkinFont.get(14)).align(Align.left).build());
    private final FLabel btnTake = add(new FLabel.ButtonBuilder().font(font)
            .text(Forge.getLocalizer().getMessage("lblWinstonTake")).command(e -> session.controller().onTake()).build());
    private final FLabel btnPass = add(new FLabel.ButtonBuilder().font(font)
            .text(Forge.getLocalizer().getMessage("lblWinstonPass")).command(e -> session.controller().onPass()).build());
    private final CardManager pileList = add(new CardManager(false));
    private final Flash[] flashes = new Flash[3];

    private boolean started;
    private boolean saved;

    public WinstonDraftScreen(final PlannedDraft plan, final long seed) {
        super(Forge.getLocalizer().getMessage("lblWinston"));
        for (int i = 0; i < pileTiles.length; i++) {
            pileTiles[i] = add(new FLabel.Builder().font(font).align(Align.center).opaque().selectable().build());
            flashes[i] = add(new Flash());
        }
        session = WinstonSession.create(plan, this, FThreads::invokeInEdtLater,
                (key, args) -> Forge.getLocalizer().getMessage(key, args), seed, WinstonSession.DEFAULT_PAUSE_MILLIS);
        controller = session.controller();
        pileList.setup(ItemManagerConfig.DRAFT_PACK);
        btnTake.setEnabled(false);
        btnPass.setEnabled(false);
    }

    @Override
    public void onActivate() {
        if (saved) {
            Forge.back(); // the deck editor was closed: leave the finished draft too
            return;
        }
        if (!started) {
            started = true;
            session.start();
        }
    }

    @Override
    public void onClose(final Consumer<Boolean> canCloseCallback) {
        if (saved || canCloseCallback == null) {
            session.close();
            if (canCloseCallback != null) {
                canCloseCallback.accept(true);
            }
            return;
        }
        FOptionPane.showConfirmDialog(Forge.getLocalizer().getMessage("lblEndDraftConfirm"),
                Forge.getLocalizer().getMessage("lblLeaveDraft"), Forge.getLocalizer().getMessage("lblLeave"),
                Forge.getLocalizer().getMessage("lblCancel"), false, result -> {
                    if (result) {
                        session.close();
                    }
                    canCloseCallback.accept(result);
                });
    }

    @Override
    protected void doLayout(final float startY, final float width, final float height) {
        final float x = PADDING;
        final float w = width - 2 * PADDING;
        float y = startY + PADDING;

        final float tileW = (w - 3 * PADDING) / 4;
        final float tileH = controlHeight * 1.4f;
        for (int i = 0; i < pileTiles.length; i++) {
            pileTiles[i].setBounds(x + i * (tileW + PADDING), y, tileW, tileH);
            flashes[i].setBounds(x + i * (tileW + PADDING), y, tileW, tileH);
        }
        deckTile.setBounds(x + 3 * (tileW + PADDING), y, tileW, tileH);
        y += tileH + PADDING;

        final float buttonW = Math.min(w / 3, controlHeight * 5);
        btnPass.setBounds(x + w - buttonW, y, buttonW, controlHeight);
        btnTake.setBounds(x + w - 2 * buttonW - PADDING, y, buttonW, controlHeight);
        lblStatus.setBounds(x, y, w - 2 * buttonW - 2 * PADDING, controlHeight);
        y += controlHeight + PADDING;

        pileList.setBounds(x, y, w, Math.max(0, startY + height - y - PADDING));
    }

    // ---- WinstonDraftView (called on the UI thread)

    @Override
    public void showPiles(final List<PileInfo> piles) {
        for (final PileInfo pile : piles) {
            final FLabel tile = pileTiles[pile.index()];
            tile.setText(Forge.getLocalizer().getMessage("lblWinstonPileCount", pile.index() + 1, pile.size()));
            tile.setSelected(pile.evaluated());
            if (pile.evaluated() && pile.cards() != null) {
                pileList.setCaption(Forge.getLocalizer().getMessage("lblWinstonEvaluating", pile.index() + 1));
                pileList.setPool(ItemPool.createFrom(pile.cards(), PaperCard.class), true);
            }
        }
    }

    @Override
    public void showDeck(final int cardsLeft) {
        deckTile.setText(Forge.getLocalizer().getMessage("lblWinstonDeckCount", cardsLeft));
    }

    @Override
    public void showStatus(final String status) {
        lblStatus.setText(status);
    }

    @Override
    public void showLogLine(final String line) {
        // The piles flash instead of a log.
    }

    @Override
    public void flashPile(final int pile, final boolean taken) {
        flashes[pile].start(taken);
    }

    @Override
    public void showPool(final List<PaperCard> pool) {
        // The pool is shown in the deck editor when the draft ends; the status line keeps the count.
        lblStatus.setText(lblStatus.getText() + " (" + pool.size() + ")");
    }

    @Override
    public void setActionsEnabled(final boolean enabled) {
        btnTake.setEnabled(enabled);
        btnPass.setEnabled(enabled);
    }

    @Override
    public void showFinished() {
        askForName();
    }

    private void askForName() {
        FOptionPane.showInputDialog(Forge.getLocalizer().getMessage("lblSaveDraftAs") + "?", name -> {
            if (name == null || name.isEmpty()) {
                askForName(); // re-prompt if the player does not pick a name
                return;
            }
            for (final DeckGroup existing : FModel.getDecks().getWinston()) {
                if (name.equalsIgnoreCase(existing.getName())) {
                    FOptionPane.showConfirmDialog(
                            Forge.getLocalizer().getMessage("lblAlreadyDeckName") + name
                                    + Forge.getLocalizer().getMessage("lblOverwriteConfirm"),
                            Forge.getLocalizer().getMessage("lblOverwriteDeck"), false, overwrite -> {
                                if (overwrite) {
                                    finish(name);
                                } else {
                                    askForName();
                                }
                            });
                    return;
                }
            }
            finish(name);
        });
    }

    private void finish(final String name) {
        saved = true;
        session.close();
        final Deck human = controller.humanDeck(name);
        final DeckGroup finished = controller.finishedGroup(name, human);
        FModel.getDecks().getWinston().add(finished);
        Forge.openScreen(new FDeckEditor(FDeckEditor.EditorConfigWinston, finished));
    }

    /** A colour laid over a pile tile that fades out: green when the AI took the pile, red when it passed. */
    private static final class Flash extends FDisplayObject {
        private long startedAt;
        private boolean taken;

        void start(final boolean taken0) {
            taken = taken0;
            startedAt = System.currentTimeMillis();
        }

        @Override
        public void draw(final Graphics g) {
            final long age = System.currentTimeMillis() - startedAt;
            if (startedAt == 0 || age >= FLASH_MILLIS) {
                return;
            }
            final float alpha = 0.7f * (1f - (float) age / FLASH_MILLIS);
            g.fillRect(taken ? new Color(0.1f, 0.75f, 0.2f, alpha) : new Color(0.85f, 0.15f, 0.15f, alpha),
                    0, 0, getWidth(), getHeight());
        }
    }
}
