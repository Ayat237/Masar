package eg.masar.admin.dto;

public record TopStationDto(
        String stationId,
        String nameEn,
        String nameAr,
        long searchCount
) {}
