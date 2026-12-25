package eg.masar.me.dto;

import java.time.Instant;

public record SavedRouteDto(
        String routeId,
        String name,
        Integer durationSec,
        Integer stopCount,
        Integer transferCount,
        String estimateType,
        Integer fareEgp,
        Instant savedAt,
        String fromStationId,
        String toStationId
) {}
