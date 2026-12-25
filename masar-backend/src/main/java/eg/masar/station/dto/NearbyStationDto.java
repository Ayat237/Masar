package eg.masar.station.dto;

import eg.masar.line.dto.LineRefDto;

import java.util.List;

public record NearbyStationDto(
        String id,
        String nameEn,
        String nameAr,
        double lat,
        double lon,
        String status,
        List<LineRefDto> lines,
        long distanceM
) {}
