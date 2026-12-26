package eg.masar.admin.dto;

public record LandmarkDto(
        String landmarkId,
        String nameEn,
        String nameAr,
        String stationId,
        String stationNameEn,
        String stationNameAr,
        Integer distanceM,
        String visitorStatus,
        long nearbyStationCount
) {}
