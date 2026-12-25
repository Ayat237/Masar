package eg.masar.station;

import eg.masar.station.dto.NearbyRequest;
import eg.masar.station.dto.NearbyStationDto;
import eg.masar.station.dto.StationDto;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/stations")
@RequiredArgsConstructor
public class StationController {

    private final StationQueryService stationQueryService;

    @GetMapping
    public List<StationDto> list(
            @RequestParam(value = "q", required = false) String query,
            @RequestParam(value = "mode", required = false) String mode,
            @RequestParam(value = "limit", required = false) Integer limit) {
        return stationQueryService.list(query, mode, limit);
    }

    @GetMapping("/{stationId}")
    public StationDto get(@PathVariable String stationId) {
        return stationQueryService.findById(stationId);
    }

    @PostMapping("/nearby")
    public List<NearbyStationDto> nearby(@Valid @RequestBody NearbyRequest request) {
        return stationQueryService.findNearby(request.lat(), request.lon(), request.effectiveLimit());
    }
}
