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
     * Pick the leg's "towards" station: a terminus that the train reaches by continuing past the leg's
     * last stop. Before a branch several termini qualify, and the first by sequence is used.
     */
    private StationDto terminusFor(LineRefDto line, List<StationDto> stops) {
        var firstStop = stops.get(0);
        var endStop = stops.get(stops.size() - 1);
        var resultOpt = neo4j.query("""
                MATCH (l:Line {lineId: $lineId})-[:HAS_STOP]->(first:StopOnLine)-[:AT_STATION]->(:Station {stationId: $firstId})
                MATCH (l)-[:HAS_STOP]->(last:StopOnLine)-[:AT_STATION]->(:Station {stationId: $lastId})
                MATCH (l)-[:HAS_STOP]->(terminus:StopOnLine)
                WHERE terminus <> first AND size([(terminus)-[:NEXT]->() | 1]) = 1
                MATCH p = shortestPath((first)-[:NEXT*..80]->(terminus))
                WITH p, last, terminus
                WHERE last IN nodes(p)
                MATCH (terminus)-[:AT_STATION]->(t:Station)
                RETURN t.stationId AS id, t.nameEn AS nameEn, t.nameAr AS nameAr,
                       t.location.latitude AS lat, t.location.longitude AS lon, t.status AS status
                ORDER BY terminus.sequence
                LIMIT 1
                """)
                .bindAll(Map.of("lineId", line.id(), "firstId", firstStop.id(), "lastId", endStop.id()))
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
