package forge.gamemodes.limited.setup;

import forge.card.PickRule;
import forge.gamemodes.limited.setup.DraftSetupView.StartState;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.concurrent.Executor;
import java.util.function.LongSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Controller of the draft setup panel. It holds the {@link DraftSetup}, turns view events into
 * model calls, builds the packs on a background worker and starts the draft.
 */
public class DraftSetupController implements PackRowEvents {
    private final DraftSetupView view;
    private final SetCatalog catalog;
    private final PackPlanner planner;
    private final Executor worker;
    private final Executor ui;
    private final Supplier<Date> today;
    private final LongSupplier seeds;
    private final Predicate<PlannedDraft> starter;

    private DraftSetup setup;
    private boolean building;
    /** A plan that has only warnings; a second Start click on it starts the draft. */
    private PlannedDraft warnedPlan;

    public DraftSetupController(DraftSetupView view, SetCatalog catalog, PackPlanner planner, Executor worker,
                            Executor ui, Supplier<Date> today, LongSupplier seeds, Predicate<PlannedDraft> starter) {
        this.view = view;
        this.catalog = catalog;
        this.planner = planner;
        this.worker = worker;
        this.ui = ui;
        this.today = today;
        this.seeds = seeds;
        this.starter = starter;
        reset();
    }

    /** Throws the current setup away for a fresh default. */
    public final void reset() {
        setup = DraftSetup.createDefault(catalog, today.get());
        building = false;
        warnedPlan = null;
        view.setChoices(catalog.setsWithBoosters(setup.showAll()), catalog.cubeNames(), catalog.blockNames());
        view.setEditable(true);
        view.showProblems(List.of());
        view.showState(StartState.IDLE);
        refresh();
    }

    public DraftSetup setup() {
        return setup;
    }

    // ---- events from the view

    @Override
    public void onSourceChosen(int row, PackSource source) {
        edit(() -> setup.setSource(row, source));
    }

    @Override
    public void onBoosterChosen(int row, BoosterChoice choice) {
        edit(() -> setup.setBooster(row, choice));
    }

    public void onPickChosen(int row, PickRule rule) {
        edit(() -> setup.setPicks(row, rule));
    }

    @Override
    public void onPodChosen(int players) {
        edit(() -> setup.setPod(players));
    }

    @Override
    public void onAddRow() {
        edit(() -> setup.addRow());
    }

    @Override
    public void onRemoveRow(int row) {
        edit(() -> setup.removeRow(row));
    }

    @Override
    public void onFollowAbove(int row, PackRows.FieldKind kind) {
        edit(() -> setup.followAbove(row, kind));
    }

    /** @param kind "chaos" or "reroll" */
    @Override
    public void onFill(String kind) {
        edit(() -> "reroll".equals(kind)
                ? setup.rerollAll()
                : setup.fillChaos(catalog.setsWithBoosters(setup.showAll()), new Random(seeds.getAsLong())));
    }

    @Override
    public void onFillBlock(String block) {
        edit(() -> setup.fillBlock(catalog.blockPacks(block)));
    }

    @Override
    public void onImportCube(String cube) {
        edit(() -> setup.fillImport(cube));
    }

    @Override
    public void onRerollAll() {
        onFill("reroll");
    }

    @Override
    public void onShowAll(boolean showAll) {
        edit(() -> {
            setup.setShowAll(showAll);
            view.setChoices(catalog.setsWithBoosters(showAll), catalog.cubeNames(), catalog.blockNames());
            return Optional.empty();
        });
    }

    @Override
    public void onStart() {
        if (building) {
            return;
        }
        if (warnedPlan != null) {
            PlannedDraft plan = warnedPlan;
            warnedPlan = null;
            launch(plan);
            return;
        }
        build();
    }

    // ---- internals

    private void edit(Supplier<Optional<String>> change) {
        if (building) {
            return;
        }
        warnedPlan = null;
        Optional<String> note = change.get();
        view.showNote(note.orElse(""));
        view.showProblems(List.of());
        view.showState(StartState.IDLE);
        refresh();
    }

    private void refresh() {
        ResolvedSetup resolved = setup.resolve();
        List<List<String>> options = new ArrayList<>();
        for (ResolvedRow row : resolved.rows()) {
            options.add(row.source() instanceof PackSource.SetSource set ? catalog.boostersOf(set.code()) : List.of());
        }
        view.showRows(resolved.rows(), options);
        view.showPod(resolved.pod(), !resolved.podIsDefault());
        int packs = resolved.rows().size() * resolved.pod();
        List<DraftSetupView.Estimate> estimates = new ArrayList<>();
        for (java.util.Map.Entry<String, StockMode> stock : setup.stock().entrySet()) {
            if (stock.getValue() != StockMode.EACH_CARD_ONCE) {
                continue;
            }
            int rows = 0;
            for (ResolvedRow row : resolved.rows()) {
                if (row.source() instanceof PackSource.CubeSource cube && cube.name().equals(stock.getKey())) {
                    rows++;
                }
            }
            int needed = rows * resolved.pod() * catalog.cubePackSize(stock.getKey());
            int has = catalog.cubeCardCount(stock.getKey());
            if (needed > 0 && has > 0) {
                estimates.add(new DraftSetupView.Estimate(stock.getKey(), needed, has));
            }
        }
        view.showTotals(packs, estimates);
    }

    private void build() {
        building = true;
        view.setEditable(false);
        view.showState(StartState.BUILDING);
        view.showNote("");
        final ResolvedSetup resolved = setup.resolve();
        final long seed = seeds.getAsLong();
        worker.execute(() -> {
            PlanResult result;
            try {
                result = planner.plan(resolved, seed);
            } catch (RuntimeException e) {
                final String message = String.valueOf(e.getMessage());
                ui.execute(() -> fail(message));
                return;
            }
            final PlanResult done = result;
            ui.execute(() -> finish(done));
        });
    }

    private void fail(String message) {
        building = false;
        view.setEditable(true);
        view.showProblems(List.of(new Problem(0, "", 0, 0, false, message)));
        view.showState(StartState.PROBLEMS);
    }

    private void finish(PlanResult result) {
        building = false;
        view.setEditable(true);
        view.showProblems(result.problems());
        if (result.hasErrors()) {
            view.showState(StartState.PROBLEMS);
        } else if (result.hasWarnings()) {
            warnedPlan = result.draft();
            view.showState(StartState.WARNINGS);
        } else {
            launch(result.draft());
        }
    }

    private void launch(PlannedDraft plan) {
        if (starter.test(plan)) {
            view.showState(StartState.STARTED);
            reset();
        } else {
            view.showState(StartState.IDLE);
        }
    }
}
