package forge.screens.deckeditor.views;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.List;

import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingConstants;

import forge.gamemodes.limited.winston.WinstonDraftView.PileInfo;
import forge.toolbox.FButton;
import forge.toolbox.FLabel;
import forge.util.Localizer;
import net.miginfocom.swing.MigLayout;

/**
 * The Winston table: three piles and the deck as stacks with their card counts, the pile being
 * evaluated marked by a heavy outline and a caption, Take and Pass buttons, and a log of what the AI
 * seats did. Opponent cards are never shown, only counts.
 */
@SuppressWarnings("serial")
public class VWinstonPiles extends JPanel {
    private static final int TILE_W = 150;
    private static final int TILE_H = 110;

    private final Localizer localizer = Localizer.getInstance();
    private final Tile[] piles = new Tile[3];
    private final Tile deck = new Tile();
    private final FLabel lblStatus = new FLabel.Builder().fontSize(14).fontAlign(SwingConstants.LEFT).build();
    private final FButton btnTake = new FButton(localizer.getMessage("lblWinstonTake"));
    private final FButton btnPass = new FButton(localizer.getMessage("lblWinstonPass"));
    private final JTextArea log = new JTextArea(4, 40);

    public VWinstonPiles(final Runnable onTake, final Runnable onPass) {
        super(new MigLayout("insets 4, gap 8, wrap 4", "[]8[]8[]8[]"));
        setOpaque(false);
        for (int i = 0; i < piles.length; i++) {
            piles[i] = new Tile();
            add(piles[i], "w " + TILE_W + "!, h " + TILE_H + "!");
        }
        add(deck, "w " + TILE_W + "!, h " + TILE_H + "!");

        final JPanel actions = new JPanel(new MigLayout("insets 0, gap 8"));
        actions.setOpaque(false);
        actions.add(lblStatus, "growx, pushx");
        actions.add(btnTake, "w 140!, h 30!");
        actions.add(btnPass, "w 140!, h 30!");
        add(actions, "span 4, growx");

        log.setEditable(false);
        log.setLineWrap(true);
        log.setWrapStyleWord(true);
        add(new JScrollPane(log), "span 4, growx, h 80!");

        btnTake.addActionListener(e -> onTake.run());
        btnPass.addActionListener(e -> onPass.run());
        btnTake.setEnabled(false);
        btnPass.setEnabled(false);
        deck.setCaption(localizer.getMessage("lblWinstonDeckCount", 0));
    }

    public void setPiles(final List<PileInfo> infos) {
        for (final PileInfo info : infos) {
            piles[info.index()].set(info.size(), info.evaluated(),
                    localizer.getMessage("lblWinstonPileCount", info.index() + 1, info.size()));
        }
    }

    /** Flashes a pile green when the AI took it and red when it passed. */
    public void flash(final int pile, final boolean taken) {
        piles[pile].flash(taken);
    }

    public void setDeck(final int cardsLeft) {
        deck.set(cardsLeft, false, localizer.getMessage("lblWinstonDeckCount", cardsLeft));
    }

    public void setStatus(final String status) {
        lblStatus.setText(status);
    }

    public void addLogLine(final String line) {
        log.append(line + "\n");
        log.setCaretPosition(log.getDocument().getLength());
    }

    public void setActionsEnabled(final boolean enabled) {
        btnTake.setEnabled(enabled);
        btnPass.setEnabled(enabled);
    }

    /** One stack of face-down cards with its count. A taller stack means more cards. */
    private static final class Tile extends JPanel {
        private int size;
        private boolean evaluated;
        private String caption = "";
        private long flashStart;
        private boolean flashTaken;

        Tile() {
            setOpaque(false);
            setPreferredSize(new Dimension(TILE_W, TILE_H));
        }

        void setCaption(final String caption0) {
            caption = caption0;
            repaint();
        }

        void flash(final boolean taken) {
            flashTaken = taken;
            flashStart = System.currentTimeMillis();
            final javax.swing.Timer timer = new javax.swing.Timer(40, null);
            timer.addActionListener(e -> {
                repaint();
                if (System.currentTimeMillis() - flashStart > 600) {
                    timer.stop();
                }
            });
            timer.start();
        }

        void set(final int size0, final boolean evaluated0, final String caption0) {
            size = size0;
            evaluated = evaluated0;
            caption = caption0;
            repaint();
        }

        @Override
        protected void paintComponent(final Graphics g0) {
            super.paintComponent(g0);
            final Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            final int layers = Math.min(Math.max(size, 0), 8);
            final int cardW = 46;
            final int cardH = 64;
            final int x0 = (getWidth() - cardW - 2 * layers) / 2;
            final int y0 = 8 + 2 * layers;
            for (int i = 0; i < layers; i++) {
                g.setColor(new Color(60, 50, 90));
                g.fillRoundRect(x0 + 2 * i, y0 - 2 * i, cardW, cardH, 6, 6);
                g.setColor(new Color(200, 200, 215));
                g.drawRoundRect(x0 + 2 * i, y0 - 2 * i, cardW, cardH, 6, 6);
            }
            g.setFont(getFont().deriveFont(Font.BOLD, 18f));
            g.setColor(layers == 0 ? new Color(150, 150, 150) : Color.WHITE);
            final String count = String.valueOf(size);
            final FontMetrics fm = g.getFontMetrics();
            g.drawString(count, x0 + 2 * Math.max(layers - 1, 0) + (cardW - fm.stringWidth(count)) / 2,
                    y0 - 2 * Math.max(layers - 1, 0) + (cardH + fm.getAscent()) / 2 - 3);
            g.setFont(getFont().deriveFont(evaluated ? Font.BOLD : Font.PLAIN, 12f));
            g.setColor(getForeground());
            final FontMetrics cm = g.getFontMetrics();
            g.drawString(caption, (getWidth() - cm.stringWidth(caption)) / 2, getHeight() - 6);
            if (evaluated) {
                g.setStroke(new BasicStroke(3f));
                g.setColor(new Color(240, 190, 40));
                g.drawRoundRect(2, 2, getWidth() - 5, getHeight() - 5, 10, 10);
            }
            final long age = System.currentTimeMillis() - flashStart;
            if (flashStart != 0 && age < 600) {
                final float alpha = 0.6f * (1f - age / 600f);
                g.setColor(flashTaken ? new Color(0.1f, 0.75f, 0.2f, alpha) : new Color(0.85f, 0.15f, 0.15f, alpha));
                g.fillRoundRect(2, 2, getWidth() - 4, getHeight() - 4, 10, 10);
            }
            g.dispose();
        }
    }
}
