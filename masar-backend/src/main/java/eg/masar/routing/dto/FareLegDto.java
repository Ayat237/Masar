package eg.masar.routing.dto;

public record FareLegDto(
        String mode,
        int stationsCounted,
        Integer price
) {}
