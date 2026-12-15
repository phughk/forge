package forge.gamemodes.limited.setup;

import java.util.List;

/** The planner's answer: the problems and warnings found, and the draft when there is no error. */
public record PlanResult(List<Problem> problems, PlannedDraft draft) {
    public boolean hasErrors() {
        for (Problem problem : problems) {
            if (!problem.warning()) {
                return true;
            }
        }
        return false;
    }

    public boolean hasWarnings() {
        for (Problem problem : problems) {
            if (problem.warning()) {
                return true;
            }
        }
        return false;
    }
}
