package eg.masar.routing;

import eg.masar.line.dto.LineRefDto;
import eg.masar.station.dto.StationDto;

import java.util.List;

public record PathStep(
        String stopOnLineId,
        StationDto station,
        LineRefDto line
) {
    public static StationDto stationOnly(String id, String nameEn, String nameAr,
                                          double lat, double lon, String status) {
        return new StationDto(id, nameEn, nameAr, lat, lon, status, List.of());
    }
}
