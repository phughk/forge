package forge.screens.home.sanctioned;

import forge.card.PickRule;
import forge.gamemodes.limited.BoosterDraft;
import forge.gamemodes.limited.setup.BoosterChoice;
import forge.gamemodes.limited.setup.DraftSetup;
import forge.gamemodes.limited.setup.DraftSetupController;
import forge.gamemodes.limited.setup.PackRowEvents;
import forge.gamemodes.limited.setup.DraftSetupView;
import forge.gamemodes.limited.setup.PackSource;
import forge.gamemodes.limited.setup.Problem;
import forge.gamemodes.limited.setup.ResolvedRow;
import forge.toolbox.FButton;
import forge.toolbox.FCheckBox;
import forge.toolbox.FComboBox;
import forge.toolbox.FLabel;
import forge.util.Localizer;
import net.miginfocom.swing.MigLayout;

import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingConstants;
import java.awt.Component;
import java.util.ArrayList;
import java.util.List;

/** Swing view of the draft setup panel. All decisions live in {@link DraftSetupController}. */
@SuppressWarnings("serial")
public class VDraftSetupPanel extends JPanel implements DraftSetupView {
    private static final String CUBE_PREFIX = "Cube: ";
    private static final String BLOCK_PREFIX = "Block: ";
    private static final String GENERIC = "Generic";

    private final Localizer localizer = Localizer.getInstance();
    private final FComboBox<Integer> cbPod = new FComboBox<>(new Integer[] {2, 3, 4, 5, 6, 7, 8});
    private final JPanel rowPanel = new JPanel(new MigLayout("insets 0, gap 4, wrap 6", "[][][grow][grow][][]"));
    private final FButton btnAdd = new FButton(localizer.getMessage("lblDraftSetupAddRow"));
    private final FComboBox<String> cbCubes = new FComboBox<>();
    private final FComboBox<String> cbFill = new FComboBox<>();
    private final FCheckBox chkShowAll = new FCheckBox(localizer.getMessage("lblDraftSetupShowAll"));
    private final FLabel lblTotal = new FLabel.Builder().fontSize(12).fontAlign(SwingConstants.LEFT).build();
    private final FLabel lblNote = new FLabel.Builder().fontSize(12).fontAlign(SwingConstants.LEFT).build();
    private final JPanel problemPanel = new JPanel(new MigLayout("insets 0, gap 0, wrap"));
    private final FButton btnStartDraft = new FButton(localizer.getMessage("lblDraftSetupStart"));

    private PackRowEvents controller;
    private boolean picksVisible = true;
    private List<String> setCodes = List.of();
    private boolean editable = true;
    private boolean updating;

    public VDraftSetupPanel() {
        super(new MigLayout("insets 0, gap 4, wrap", "[grow]"));
        setOpaque(false);
        rowPanel.setOpaque(false);
        problemPanel.setOpaque(false);

        final JPanel podLine = new JPanel(new MigLayout("insets 0, gap 6"));
        podLine.setOpaque(false);
        podLine.add(new FLabel.Builder().text(localizer.getMessage("lblDraftSetupPod")).fontSize(12).build());
        podLine.add(cbPod, "w 70px!");
        add(podLine);

        final JScrollPane scroll = new JScrollPane(rowPanel);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.setBorder(null);
        add(scroll, "growx, h 130px:130px:130px");

        final JPanel tools = new JPanel(new MigLayout("insets 0, gap 6"));
        tools.setOpaque(false);
        tools.add(btnAdd);
        tools.add(cbCubes, "w 200px!");
        tools.add(cbFill, "w 160px!");
        tools.add(chkShowAll);
        add(tools);

        add(lblTotal);
        add(lblNote);
        add(problemPanel, "growx");
        add(btnStartDraft, "w 200px!, h 30px!");

        cbPod.addActionListener(e -> {
            if (!updating && controller != null && cbPod.getSelectedItem() != null) {
                controller.onPodChosen((Integer) cbPod.getSelectedItem());
            }
        });
        btnAdd.addActionListener(e -> fire(() -> controller.onAddRow()));
        cbCubes.addActionListener(e -> {
            if (!updating && controller != null && cbCubes.getSelectedIndex() > 0) {
                final String cube = cbCubes.getSelectedItem().toString();
                fire(() -> controller.onImportCube(cube));
                updating = true;
                cbCubes.setSelectedIndex(0);
                updating = false;
            }
        });
        cbFill.addActionListener(e -> {
            if (!updating && controller != null && cbFill.getSelectedIndex() >= 0) {
                final int index = cbFill.getSelectedIndex();
                final String kind = index == 0 ? "chaos" : "reroll";
                final String block = index > 1 ? cbFill.getItemAt(index).substring(BLOCK_PREFIX.length()) : null;
                fire(() -> {
                    if (block != null) {
                        controller.onFillBlock(block);
                    } else {
                        controller.onFill(kind);
                    }
                });
                updating = true;
                cbFill.setSelectedIndex(-1);
                updating = false;
            }
        });
        chkShowAll.addActionListener(e -> fire(() -> controller.onShowAll(chkShowAll.isSelected())));
        btnStartDraft.addActionListener(e -> fire(() -> controller.onStart()));
    }

    public void setController(PackRowEvents controller) {
        this.controller = controller;
    }

    public FButton getBtnStartDraft() {
        return btnStartDraft;
    }

    private void fire(Runnable event) {
        if (!updating && controller != null) {
            event.run();
        }
    }

    // ---- IDraftSetupView

    @Override
    public void showRows(List<ResolvedRow> rows, List<List<String>> boosterOptions) {
        updating = true;
        try {
            rowPanel.removeAll();
            for (int i = 0; i < rows.size(); i++) {
                addRow(i, rows.get(i), boosterOptions.get(i));
            }
            btnAdd.setEnabled(editable && rows.size() < DraftSetup.MAX_ROWS);
            rowPanel.revalidate();
            rowPanel.repaint();
        } finally {
            updating = false;
        }
    }

    private void addRow(final int index, final ResolvedRow row, final List<String> boosters) {
        rowPanel.add(new FLabel.Builder().text(String.valueOf(index + 1)).fontSize(12).build(), "w 24px!");

        final String state = row.boosterFellBack() ? "!" : (row.sourceManual() ? "*" : "=");
        final FLabel lblState = new FLabel.Builder().text(state).fontSize(12).build();
        lblState.setToolTipText(row.boosterFellBack() && row.fallbackNote() != null ? row.fallbackNote()
                : row.sourceManual() ? localizer.getMessage("lblDraftSetupByHand")
                : localizer.getMessage("lblDraftSetupFollows"));
        rowPanel.add(lblState, "w 20px!");

        final FComboBox<String> source = new FComboBox<>();
        for (final String code : setCodes) {
            source.addItem(code);
        }
        for (final String cube : cubeNames) {
            source.addItem(CUBE_PREFIX + cube);
        }
        final String current = row.source() instanceof PackSource.CubeSource cube ? CUBE_PREFIX + cube.name()
                : ((PackSource.SetSource) row.source()).code();
        if (((javax.swing.DefaultComboBoxModel<String>) source.getModel()).getIndexOf(current) < 0) {
            source.addItem(current);
        }
        source.setSelectedItem(current);
        source.setEnabled(editable);
        source.addActionListener(e -> {
            final Object chosen = source.getSelectedItem();
            if (!updating && controller != null && chosen != null) {
                final String text = chosen.toString();
                fire(() -> controller.onSourceChosen(index, text.startsWith(CUBE_PREFIX)
                        ? new PackSource.CubeSource(text.substring(CUBE_PREFIX.length()))
                        : new PackSource.SetSource(text)));
            }
        });
        rowPanel.add(source, "growx");

        final FComboBox<String> booster = new FComboBox<>();
        if (boosters.isEmpty()) {
            booster.addItem("-");
            booster.setEnabled(false);
        } else {
            for (final String name : boosters) {
                booster.addItem(name);
            }
            booster.addItem(GENERIC);
            booster.setSelectedItem(row.generic() ? GENERIC : row.boosterName());
            booster.setEnabled(editable);
            booster.addActionListener(e -> {
                final Object chosen = booster.getSelectedItem();
                if (chosen != null) {
                    fire(() -> controller.onBoosterChosen(index,
                            GENERIC.equals(chosen) ? BoosterChoice.GENERIC : BoosterChoice.of(chosen.toString())));
                }
            });
        }
        rowPanel.add(booster, "growx");

        if (picksVisible) {
            final FComboBox<String> picks = new FComboBox<>();
            for (final PickRule rule : BoosterDraft.PICK_CHOICES) {
                picks.addItem(BoosterDraft.picksLabel(rule));
            }
            picks.setSelectedIndex(Math.max(0, BoosterDraft.PICK_CHOICES.indexOf(row.pick())));
            picks.setEnabled(editable);
            picks.addActionListener(e -> {
                final int chosen = picks.getSelectedIndex();
                if (chosen >= 0 && controller instanceof DraftSetupController draft) {
                    fire(() -> draft.onPickChosen(index, BoosterDraft.PICK_CHOICES.get(chosen)));
                }
            });
            rowPanel.add(picks, "w 150px!");
        }

        if (index == 0) {
            rowPanel.add(new JPanel(), "w 30px!");
        } else {
            final FButton remove = new FButton("x");
            remove.setToolTipText(localizer.getMessage("lblDraftSetupRemoveRow"));
            remove.setEnabled(editable);
            remove.addActionListener(e -> fire(() -> controller.onRemoveRow(index)));
            rowPanel.add(remove, "w 30px!");
        }
    }

    private List<String> cubeNames = List.of();

    @Override
    public void setPicksVisible(final boolean visible) {
        picksVisible = visible;
    }

    @Override
    public void showPod(int pod, boolean manual) {
        updating = true;
        cbPod.setSelectedItem(pod);
        cbPod.setToolTipText(manual ? localizer.getMessage("lblDraftSetupByHand") : null);
        updating = false;
    }

    @Override
    public void showTotals(int packs, List<Estimate> estimates) {
        final StringBuilder text = new StringBuilder(localizer.getMessage("lblDraftSetupTotal", packs));
        for (final Estimate estimate : estimates) {
            text.append("   ").append(localizer.getMessage("lblDraftSetupEstimate", estimate.needed(), estimate.cube()))
                .append(" (").append(estimate.has()).append(")");
        }
        lblTotal.setText(text.toString());
    }

    @Override
    public void showNote(String note) {
        lblNote.setText(note == null ? "" : note);
    }

    @Override
    public void showProblems(List<Problem> problems) {
        problemPanel.removeAll();
        for (final Problem problem : problems) {
            problemPanel.add(new FLabel.Builder().text(problem.toString()).fontSize(12)
                    .fontAlign(SwingConstants.LEFT).build());
        }
        problemPanel.revalidate();
        problemPanel.repaint();
    }

    @Override
    public void showState(StartState state) {
        switch (state) {
            case BUILDING:
                btnStartDraft.setText(localizer.getMessage("lblDraftSetupBuilding"));
                btnStartDraft.setEnabled(false);
                break;
            case WARNINGS:
                btnStartDraft.setText(localizer.getMessage("lblDraftSetupStartAnyway"));
                btnStartDraft.setEnabled(true);
                break;
            default:
                btnStartDraft.setText(localizer.getMessage("lblDraftSetupStart"));
                btnStartDraft.setEnabled(editable);
                break;
        }
    }

    @Override
    public void setEditable(boolean editable) {
        this.editable = editable;
        cbPod.setEnabled(editable);
        cbCubes.setEnabled(editable);
        cbFill.setEnabled(editable);
        chkShowAll.setEnabled(editable);
        btnAdd.setEnabled(editable);
        for (final Component component : rowPanel.getComponents()) {
            component.setEnabled(editable);
        }
    }

    @Override
    public void setChoices(List<String> setCodes, List<String> cubeNames, List<String> blockNames) {
        this.setCodes = new ArrayList<>(setCodes);
        this.cubeNames = new ArrayList<>(cubeNames);
        updating = true;
        cbCubes.removeAllItems();
        cbCubes.addItem(localizer.getMessage("lblDraftSetupCubes"));
        for (final String cube : cubeNames) {
            cbCubes.addItem(cube);
        }
        cbFill.removeAllItems();
        cbFill.addItem(localizer.getMessage("lblDraftSetupFill"));
        cbFill.addItem(localizer.getMessage("lblDraftSetupReroll"));
        for (final String block : blockNames) {
            cbFill.addItem(BLOCK_PREFIX + block);
        }
        cbFill.setSelectedIndex(-1);
        updating = false;
    }
}
