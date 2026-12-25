package eg.masar.routing.dto;

import java.util.List;

public record FareDto(
        String currency,
        Integer total,
        List<FareLegDto> legs,
        String fareVersion,
        String note
) {}
