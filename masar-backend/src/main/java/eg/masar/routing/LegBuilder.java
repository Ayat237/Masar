package eg.masar.routing;

import eg.masar.line.dto.LineRefDto;
import eg.masar.routing.dto.RouteLegDto;
import eg.masar.station.dto.StationDto;
import lombok.RequiredArgsConstructor;
import org.springframework.data.neo4j.core.Neo4jClient;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class LegBuilder {

    private final Neo4jClient neo4j;

    public List<RouteLegDto> build(List<PathStep> path) {
        if (path == null || path.size() < 2) return List.of();

        var legs = new ArrayList<RouteLegDto>();
        var currentLine = path.get(0).line();
        var currentStops = new ArrayList<StationDto>();
        currentStops.add(path.get(0).station());

        for (int i = 1; i < path.size(); i++) {
            var step = path.get(i);
            if (step.line().id().equals(currentLine.id())) {
                currentStops.add(step.station());
            } else {
                if (currentStops.size() >= 2) legs.add(new RouteLegDto(currentLine, terminusFor(currentLine, currentStops), currentStops));
                currentLine = step.line();
                currentStops = new ArrayList<>();
                currentStops.add(step.station());
            }
        }
        if (currentStops.size() >= 2) legs.add(new RouteLegDto(currentLine, terminusFor(currentLine, currentStops), currentStops));
        return legs;
    }

    /**
     * Pick the leg's "towards" station — the terminus of the line closer to the leg's end direction.
     * Sample data has no direction info, so we pick the terminus whose sequence sits past the leg end.
     */
    private StationDto terminusFor(LineRefDto line, List<StationDto> stops) {
        var endStop = stops.get(stops.size() - 1);
        var resultOpt = neo4j.query("""
                MATCH (l:Line {lineId: $lineId})-[:HAS_STOP]->(sol:StopOnLine)
                WITH sol, size([(sol)-[:NEXT]->() | 1]) AS deg
                WHERE deg = 1
                MATCH (sol)-[:AT_STATION]->(t:Station)
                WHERE t.stationId <> $excludeId
                RETURN t.stationId AS id, t.nameEn AS nameEn, t.nameAr AS nameAr,
                       t.location.latitude AS lat, t.location.longitude AS lon, t.status AS status
                LIMIT 1
                """)
                .bindAll(Map.of("lineId", line.id(), "excludeId", endStop.id()))
                .fetch().one();
        if (resultOpt.isEmpty()) return endStop;
        var row = resultOpt.get();
        return new StationDto(
                (String) row.get("id"),
                (String) row.get("nameEn"),
                (String) row.get("nameAr"),
                ((Number) row.get("lat")).doubleValue(),
                ((Number) row.get("lon")).doubleValue(),
                (String) row.get("status"),
                List.of());
    }
}
