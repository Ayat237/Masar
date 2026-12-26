package eg.masar.routing.dto;

import java.time.Instant;
import java.util.List;

public record RoutePlanResponse(
        String routeId,
        Optimization requestedPreference,
        Optimization appliedPreference,
        String estimateType,
        Integer durationSec,
        int stopCount,
        int transferCount,
        List<RouteLegDto> legs,
        FareDto fare,
        Instant dataUpdatedAt
) {}
