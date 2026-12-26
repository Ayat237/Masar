package eg.masar.admin.dto;

public record TopTripDto(
        String fromStationId,
        String fromNameEn,
        String fromNameAr,
        String toStationId,
        String toNameEn,
        String toNameAr,
        long tripCount
) {}
