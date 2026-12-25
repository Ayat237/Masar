package eg.masar.line;

import eg.masar.common.ApiException;
import eg.masar.common.ErrorCode;
import eg.masar.line.domain.Line;
import eg.masar.line.dto.LineDetailDto;
import eg.masar.seed.SampleNetwork;
import eg.masar.station.StationQueryService;
import eg.masar.station.dto.StationDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class LineService {

    private final LineRepository lineRepository;
    private final StationQueryService stationQueryService;

    public List<LineDetailDto> listAll() {
        return lineRepository.findAll().stream()
                .sorted(Comparator.comparing(l -> l.getLineId() == null ? "" : l.getLineId()))
                .map(this::toDetail)
                .toList();
    }

    public LineDetailDto getById(String lineId) {
        var line = lineRepository.findById(lineId)
                .orElseThrow(() -> ApiException.notFound(ErrorCode.LINE_NOT_FOUND, "Line not found: " + lineId));
        return toDetail(line);
    }

    private LineDetailDto toDetail(Line line) {
        var services = SampleNetwork.LINES.stream()
                .filter(l -> l.lineId().equals(line.getLineId()))
                .findFirst()
                .map(seed -> seed.services().stream()
                        .map(this::hydrateService)
                        .toList())
                .orElse(List.of());

        return new LineDetailDto(
                line.getLineId(), line.getNameEn(), line.getNameAr(),
                line.getBadge(), line.getColor(), line.getMode(), line.getStatus(),
                services);
    }

    private List<StationDto> hydrateService(List<SampleNetwork.StationRow> service) {
        var seen = new LinkedHashSet<String>();
        var ids = new ArrayList<String>(service.size());
        for (var row : service) {
            var id = SampleNetwork.stationId(row.en());
            if (seen.add(id)) ids.add(id);
        }
        var byId = stationQueryService.loadByIds(ids).stream()
                .collect(Collectors.toMap(StationDto::id, s -> s));
        return ids.stream().map(byId::get).filter(s -> s != null).toList();
    }
}
