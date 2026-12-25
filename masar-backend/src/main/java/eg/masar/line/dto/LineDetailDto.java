package eg.masar.line.dto;

import eg.masar.station.dto.StationDto;

import java.util.List;

public record LineDetailDto(
        String id,
        String nameEn,
        String nameAr,
        String badge,
        String color,
        String mode,
        String status,
        List<List<StationDto>> services
) {}
