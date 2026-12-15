package forge.screens.limited;

import com.badlogic.gdx.utils.Align;

import forge.Forge;
import forge.assets.FSkinFont;
import forge.card.CardEdition;
import forge.card.PickRule;
import forge.gamemodes.limited.BoosterDraft;
import forge.gamemodes.limited.setup.BoosterChoice;
import forge.gamemodes.limited.setup.DraftSetup;
import forge.gamemodes.limited.setup.DraftSetupController;
import forge.gamemodes.limited.setup.DraftSetupView;
import forge.gamemodes.limited.setup.PackRowEvents;
import forge.gamemodes.limited.setup.PackSource;
import forge.gamemodes.limited.setup.Problem;
import forge.gamemodes.limited.setup.ResolvedRow;
import forge.model.FModel;
import forge.toolbox.FCheckBox;
import forge.toolbox.FComboBox;
import forge.toolbox.FLabel;
import forge.toolbox.FScrollPane;
import forge.toolbox.FTextArea;
import forge.util.Utils;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * The libGDX setup pane of the adventure "classic" mode, shared by the Booster Draft and Winston setup
 * screens. Winston hides the picks column through {@link #setPicksVisible}.
 */
public final class DraftSetupPane extends FScrollPane implements DraftSetupView {
    private static final float PADDING = Utils.scale(10);

    /** One row of the setup: source, booster, picks and a remove button. */
    private static final class RowViews {
        final FLabel index = new FLabel.Builder().font(FSkinFont.get(12)).align(Align.center).build();
        final FComboBox<String> source = new FComboBox<>();
        final FComboBox<String> booster = new FComboBox<>();
        final FComboBox<String> picks = new FComboBox<>();
        FLabel remove;
    }

    private static final String CUBE_PREFIX = "Cube: ";
    private static final String BLOCK_PREFIX = "Block: ";
    private static final String GENERIC = "Generic";

    private final float controlHeight = Utils.AVG_FINGER_HEIGHT * 0.6f;
    private final FSkinFont font = FSkinFont.get(12);

    private PackRowEvents controller;
    private boolean picksVisible = true;
    private final Consumer<Boolean> startEnabled;
    private boolean updating;
    private boolean editable = true;

    private final FComboBox<String> cbPod = add(new FComboBox<>(new String[] {"2", "3", "4", "5", "6", "7", "8"}));
    private final List<RowViews> rows = new ArrayList<>();
    private final FLabel btnAdd = add(new FLabel.ButtonBuilder().font(font)
            .text(Forge.getLocalizer().getMessage("lblDraftSetupAddRow"))
            .command(e -> fire(() -> controller.onAddRow())).build());
    private final FComboBox<String> cbCubes = add(new FComboBox<>());
    private final FComboBox<String> cbFill = add(new FComboBox<>());
    private final FCheckBox chkShowAll = add(new FCheckBox(Forge.getLocalizer().getMessage("lblDraftSetupShowAll")));
    private final FLabel lblTotal = add(new FLabel.Builder().font(font).align(Align.left).build());
    private final FTextArea txtNote = add(new FTextArea(false));
    private final FTextArea txtProblems = add(new FTextArea(false));

    private final Map<String, PackSource> sourceByLabel = new HashMap<>();
    private final Map<PackSource, String> labelBySource = new HashMap<>();
    private List<String> sourceLabels = List.of();
    private List<String> blockNames = List.of();

    /** @param startEnabled called with whether the screen's Start button may be pressed */
    public DraftSetupPane(final Consumer<Boolean> startEnabled) {
        this.startEnabled = startEnabled;
        cbPod.setFont(font);
        cbPod.setLabel(Forge.getLocalizer().getMessage("lblDraftSetupPod") + ": ");
        cbPod.setChangedHandler(e -> {
            if (!updating && controller != null && cbPod.getSelectedItem() != null) {
                final int players = Integer.parseInt(cbPod.getSelectedItem());
                fire(() -> controller.onPodChosen(players));
            }
        });
        cbCubes.setFont(font);
        cbCubes.setChangedHandler(e -> {
            final int index = cbCubes.getSelectedIndex();
            if (!updating && controller != null && index > 0) {
                final String cube = cbCubes.getSelectedItem();
                fire(() -> controller.onImportCube(cube));
                resetMenu(cbCubes, 0);
            }
        });
        cbFill.setFont(font);
        cbFill.setChangedHandler(e -> {
            final int index = cbFill.getSelectedIndex();
            if (!updating && controller != null && index >= 0) {
                final String block = index > 1 ? cbFill.getSelectedItem().substring(BLOCK_PREFIX.length()) : null;
                fire(() -> {
                    if (block != null) {
                        controller.onFillBlock(block);
                    } else {
                        controller.onFill(index == 0 ? "chaos" : "reroll");
                    }
                });
                resetMenu(cbFill, -1);
            }
        });
        chkShowAll.setFont(font);
        chkShowAll.setCommand(e -> fire(() -> controller.onShowAll(chkShowAll.isSelected())));
        txtNote.setFont(font);
        txtNote.setTextColor(FLabel.getInlineLabelColor());
        txtProblems.setFont(font);
        txtProblems.setTextColor(FLabel.getInlineLabelColor());
    }

    public void setController(final PackRowEvents events) {
        this.controller = events;
    }

    public void refreshFromController() {
        revalidate();
    }

    private void fire(final Runnable event) {
        if (!updating && controller != null && editable) {
            event.run();
        }
    }

    private void resetMenu(final FComboBox<String> menu, final int index) {
        updating = true;
        menu.setSelectedIndex(index);
        updating = false;
    }

    // ---- layout

    @Override
    protected ScrollBounds layoutAndGetScrollBounds(final float visibleWidth, final float visibleHeight) {
        final float w = visibleWidth - 2 * PADDING;
        final float x = PADDING;
        float y = PADDING;
        final float gap = PADDING / 2;

        cbPod.setBounds(x, y, Math.min(w, 8 * controlHeight), controlHeight);
        y += controlHeight + gap;

        for (final RowViews row : rows) {
            final float indexW = controlHeight;
            final float removeW = controlHeight;
            row.index.setBounds(x, y, indexW, controlHeight);
            final float sourceW = w - indexW - removeW - 2 * gap;
            row.source.setBounds(x + indexW + gap, y, sourceW, controlHeight);
            if (row.remove != null) {
                row.remove.setBounds(x + w - removeW, y, removeW, controlHeight);
            }
            y += controlHeight + gap / 2;
            if (picksVisible) {
                final float half = (w - indexW - gap - gap) / 2;
                row.booster.setBounds(x + indexW + gap, y, half, controlHeight);
                row.picks.setBounds(x + indexW + gap + half + gap, y, half, controlHeight);
            } else {
                row.booster.setBounds(x + indexW + gap, y, w - indexW - gap, controlHeight);
            }
            y += controlHeight + gap;
        }

        btnAdd.setBounds(x, y, w, controlHeight);
        y += controlHeight + gap;
        cbCubes.setBounds(x, y, w, controlHeight);
        y += controlHeight + gap;
        cbFill.setBounds(x, y, w, controlHeight);
        y += controlHeight + gap;
        chkShowAll.setBounds(x, y, w, controlHeight);
        y += controlHeight + gap;
        lblTotal.setBounds(x, y, w, controlHeight);
        y += controlHeight + gap;
        final float noteH = txtNote.getPreferredHeight(w);
        txtNote.setBounds(x, y, w, noteH);
        y += noteH + gap;
        final float problemH = txtProblems.getPreferredHeight(w);
        txtProblems.setBounds(x, y, w, problemH);
        y += problemH + PADDING;
        return new ScrollBounds(visibleWidth, y);
    }

    // ---- DraftSetupView

    @Override
    public void showRows(final List<ResolvedRow> resolved, final List<List<String>> boosterOptions) {
        updating = true;
        try {
            for (final RowViews old : rows) {
                remove(old.index);
                remove(old.source);
                remove(old.booster);
                if (picksVisible) {
                    remove(old.picks);
                }
                if (old.remove != null) {
                    remove(old.remove);
                }
            }
            rows.clear();
            for (int i = 0; i < resolved.size(); i++) {
                rows.add(buildRow(i, resolved.get(i), boosterOptions.get(i)));
            }
            btnAdd.setEnabled(editable && resolved.size() < DraftSetup.MAX_ROWS);
        } finally {
            updating = false;
        }
        revalidate();
    }

    private RowViews buildRow(final int index, final ResolvedRow row, final List<String> boosters) {
        final RowViews views = new RowViews();
        views.index.setText(String.valueOf(index + 1));
        add(views.index);

        final String currentSource = labelBySource.getOrDefault(row.source(), String.valueOf(row.source()));
        final List<String> sources = new ArrayList<>(sourceLabels);
        if (!sources.contains(currentSource)) {
            sources.add(currentSource);
        }
        views.source.setFont(font);
        views.source.setItems(sources, currentSource);
        views.source.setEnabled(editable);
        views.source.setChangedHandler(e -> {
            final String chosen = views.source.getSelectedItem();
            final PackSource source = chosen == null ? null : sourceByLabel.get(chosen);
            if (!updating && source != null) {
                fire(() -> controller.onSourceChosen(index, source));
            }
        });
        add(views.source);

        views.booster.setFont(font);
        if (boosters.isEmpty()) {
            views.booster.setItems(List.of("-"), "-");
            views.booster.setEnabled(false);
        } else {
            final List<String> names = new ArrayList<>(boosters);
            names.add(GENERIC);
            views.booster.setItems(names, row.generic() ? GENERIC : row.boosterName());
            views.booster.setEnabled(editable);
            views.booster.setChangedHandler(e -> {
                final String chosen = views.booster.getSelectedItem();
                if (!updating && chosen != null) {
                    fire(() -> controller.onBoosterChosen(index,
                            GENERIC.equals(chosen) ? BoosterChoice.GENERIC : BoosterChoice.of(chosen)));
                }
            });
        }
        add(views.booster);

        if (picksVisible) {
            final List<String> pickLabels = new ArrayList<>();
            for (final PickRule rule : BoosterDraft.PICK_CHOICES) {
                pickLabels.add(BoosterDraft.picksLabel(rule));
            }
            views.picks.setFont(font);
            views.picks.setItems(pickLabels, pickLabels.get(Math.max(0, BoosterDraft.PICK_CHOICES.indexOf(row.pick()))));
            views.picks.setEnabled(editable);
            views.picks.setChangedHandler(e -> {
                final int chosen = views.picks.getSelectedIndex();
                if (!updating && chosen >= 0) {
                    if (controller instanceof DraftSetupController draft) {
                        fire(() -> draft.onPickChosen(index, BoosterDraft.PICK_CHOICES.get(chosen)));
                    }
                }
            });
            add(views.picks);
        }

        if (index > 0) {
            views.remove = new FLabel.ButtonBuilder().font(font).text("x")
                    .command(e -> fire(() -> controller.onRemoveRow(index))).build();
            views.remove.setEnabled(editable);
            add(views.remove);
        }
        return views;
    }

    @Override
    public void setPicksVisible(final boolean visible) {
        picksVisible = visible;
    }

    @Override
    public void showPod(final int pod, final boolean manual) {
        updating = true;
        cbPod.setLabel(Forge.getLocalizer().getMessage("lblDraftSetupPod") + (manual ? "*" : "") + ": ");
        cbPod.setSelectedItem(String.valueOf(pod));
        updating = false;
    }

    @Override
    public void showTotals(final int packs, final List<Estimate> estimates) {
        final StringBuilder text = new StringBuilder(Forge.getLocalizer().getMessage("lblDraftSetupTotal", packs));
        for (final Estimate estimate : estimates) {
            text.append("\n").append(Forge.getLocalizer().getMessage("lblDraftSetupEstimate", estimate.needed(), estimate.cube()))
                    .append(" (").append(estimate.has()).append(")");
        }
        lblTotal.setText(text.toString());
        revalidate();
    }

    @Override
    public void showNote(final String note) {
        txtNote.setText(note == null ? "" : note);
        revalidate();
    }

    @Override
    public void showProblems(final List<Problem> problems) {
        final StringBuilder text = new StringBuilder();
        for (final Problem problem : problems) {
            if (text.length() > 0) {
                text.append("\n");
            }
            text.append(problem);
        }
        txtProblems.setText(text.toString());
        revalidate();
    }

    @Override
    public void showState(final StartState state) {
        startEnabled.accept(state != StartState.BUILDING);
        if (state == StartState.WARNINGS) {
            txtNote.setText(Forge.getLocalizer().getMessage("lblDraftSetupStartAnyway") + ": " +
                    Forge.getLocalizer().getMessage("lblDraftSetupStart"));
            revalidate();
        }
    }

    @Override
    public void setEditable(final boolean editable) {
        this.editable = editable;
        cbPod.setEnabled(editable);
        cbCubes.setEnabled(editable);
        cbFill.setEnabled(editable);
        chkShowAll.setEnabled(editable);
        btnAdd.setEnabled(editable);
    }

    @Override
    public void setChoices(final List<String> setCodes, final List<String> cubeNames, final List<String> blocks) {
        sourceByLabel.clear();
        labelBySource.clear();
        final List<String> labels = new ArrayList<>();
        for (final String code : setCodes) {
            final CardEdition edition = FModel.getMagicDb().getEditions().get(code);
            final String label = edition == null ? code : code + " - " + edition.getName();
            final PackSource source = new PackSource.SetSource(code);
            sourceByLabel.put(label, source);
            labelBySource.put(source, label);
            labels.add(label);
        }
        for (final String cube : cubeNames) {
            final String label = CUBE_PREFIX + cube;
            final PackSource source = new PackSource.CubeSource(cube);
            sourceByLabel.put(label, source);
            labelBySource.put(source, label);
            labels.add(label);
        }
        sourceLabels = labels;
        blockNames = new ArrayList<>(blocks);

        updating = true;
        final List<String> cubeItems = new ArrayList<>();
        cubeItems.add(Forge.getLocalizer().getMessage("lblDraftSetupCubes"));
        cubeItems.addAll(cubeNames);
        cbCubes.setItems(cubeItems, cubeItems.get(0));
        final List<String> fillItems = new ArrayList<>();
        fillItems.add(Forge.getLocalizer().getMessage("lblDraftSetupFill"));
        fillItems.add(Forge.getLocalizer().getMessage("lblDraftSetupReroll"));
        for (final String block : blockNames) {
            fillItems.add(BLOCK_PREFIX + block);
        }
        cbFill.setItems(fillItems, null);
        updating = false;
    }
}
