package eg.masar.me.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SavedRouteRequest(
        @NotBlank String routeId,
        @Size(max = 80) String name
) {}
