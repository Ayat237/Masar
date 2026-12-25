package eg.masar.routing;

import java.util.List;

public record PathResult(List<PathStep> steps, Double totalCost) {
    public boolean isEmpty() {
        return steps == null || steps.isEmpty();
    }
}
