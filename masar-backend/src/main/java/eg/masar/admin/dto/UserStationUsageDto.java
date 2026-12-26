package eg.masar.admin.dto;

import java.time.Instant;

public record UserStationUsageDto(
        String stationId,
        String nameEn,
        String nameAr,
        long count,
        Instant lastUsedAt
) {}
