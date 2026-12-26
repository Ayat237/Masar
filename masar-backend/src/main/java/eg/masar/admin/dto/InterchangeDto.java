package eg.masar.admin.dto;

public record InterchangeDto(
        String stationId,
        String nameEn,
        String nameAr,
        long linesServed,
        long routesPassingThrough
) {}
