package eg.masar.routing;

import eg.masar.routing.dto.Optimization;

import java.util.List;

/** {@code applied} is what was really calculated, which can differ from what the user asked for. */
public record PathResult(List<PathStep> steps, Double totalCost, Optimization applied) {
    public boolean isEmpty() {
        return steps == null || steps.isEmpty();
    }
}
