package eg.masar.fare.dto;

import java.util.List;

public record FareTableDto(
        String mode,
        String currency,
        String effectiveFrom,
        String version,
        List<FareBandDto> bands
) {}
