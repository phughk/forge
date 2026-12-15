package forge.gamemodes.limited.winston;

import forge.gamemodes.limited.setup.PackPlanner;
import forge.gamemodes.limited.setup.PackSource.CubeSource;
import forge.gamemodes.limited.setup.PlanResult;
import forge.gamemodes.limited.setup.PlannedDraft;
import forge.gamemodes.limited.setup.StaticSetCatalog;
import forge.gamemodes.limited.setup.WinstonSetup;

import java.util.Date;

/** Builds real drafts from the shipped cube, so engine tests use real cards. */
final class WinstonTestSupport {
    private WinstonTestSupport() {
    }

    static PlannedDraft plan(int pod, long seed) {
        StaticSetCatalog catalog = new StaticSetCatalog();
        WinstonSetup setup = WinstonSetup.createDefault(catalog, new Date());
        setup.setSource(0, new CubeSource("Cube Tutor 720"));
        setup.setPod(pod);
        PlanResult result = new PackPlanner().plan(setup.resolve(catalog), seed, false);
        if (result.hasErrors()) {
            throw new IllegalStateException(result.problems().toString());
        }
        return result.draft();
    }
}
