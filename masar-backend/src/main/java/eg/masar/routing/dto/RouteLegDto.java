package eg.masar.routing.dto;

import eg.masar.line.dto.LineRefDto;
import eg.masar.station.dto.StationDto;

import java.util.List;

public record RouteLegDto(
        LineRefDto line,
        StationDto towards,
        List<StationDto> stops
) {}
