package eg.masar.me.dto;

import jakarta.validation.constraints.NotBlank;

public record FavoriteRequest(@NotBlank String stationId) {}
