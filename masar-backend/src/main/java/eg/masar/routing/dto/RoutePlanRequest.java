package eg.masar.routing.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public record RoutePlanRequest(
        @NotBlank String originStationId,
        @NotBlank String destinationStationId,
        @NotNull Optimization optimization,
        List<String> allowedModes,
        OriginMethod originMethod,
        String sessionId,
        String requestId
) {}
