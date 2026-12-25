package eg.masar.me.dto;

import java.time.Instant;

public record RecentSearchDto(
        String searchId,
        Instant at,
        String optimization,
        String originMethod,
        String fromStationId,
        String fromNameEn,
        String fromNameAr,
        String toStationId,
        String toNameEn,
        String toNameAr
) {}
