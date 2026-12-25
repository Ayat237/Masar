package eg.masar.routing;

import eg.masar.line.dto.LineRefDto;
import eg.masar.routing.dto.Optimization;
import eg.masar.station.dto.StationDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.neo4j.driver.Record;
import org.springframework.data.neo4j.core.Neo4jClient;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class PathFinder {

    private static final int MAX_HOPS = 80;

    private final Neo4jClient neo4j;
    private final GraphProjectionService projection;

    public PathResult find(String fromStationId, String toStationId, Optimization optimization) {
        return switch (optimization) {
            case FEWEST_STOPS -> findFewestStops(fromStationId, toStationId);
            // Without real travel times "fastest" cannot be calculated, so report fewest stops instead.
            case FASTEST -> travelTimesKnown()
                    ? findDijkstra(fromStationId, toStationId, optimization, GraphProjectionService.WEIGHT_FAST)
                    : findFewestStops(fromStationId, toStationId);
            case FEWEST_TRANSFERS ->
                    findDijkstra(fromStationId, toStationId, optimization, GraphProjectionService.WEIGHT_TRANSFER);
        };
    }

    private boolean travelTimesKnown() {
        return neo4j.query("""
                MATCH (:StopOnLine)-[r:NEXT]->(:StopOnLine)
                RETURN count(r) > 0 AND count(r) = count(r.travelTimeSec) AS known
                """)
                .fetchAs(Boolean.class).mappedBy((ts, r) -> r.get("known").asBoolean())
                .one().orElse(false);
    }

    private PathResult findFewestStops(String from, String to) {
        var cypher = """
                MATCH (fromS:Station {stationId: $from}), (toS:Station {stationId: $to})
                WHERE fromS.status = 'OPEN' AND toS.status = 'OPEN'
                MATCH (fromS)<-[:AT_STATION]-(sa:StopOnLine)
                MATCH (toS)<-[:AT_STATION]-(sb:StopOnLine)
                WITH sa, sb LIMIT 16
                MATCH p = shortestPath((sa)-[:NEXT|TRANSFER_TO*..%d]->(sb))
                WHERE none(n IN nodes(p) WHERE n.stopOnLineId IN $closedStops)
                WITH p, length(p) AS hops
                ORDER BY hops ASC LIMIT 1
                UNWIND range(0, size(nodes(p))-1) AS idx
                WITH idx, nodes(p)[idx] AS sol, hops
                MATCH (sol)-[:AT_STATION]->(st:Station)
                MATCH (l:Line)-[:HAS_STOP]->(sol)
                RETURN idx, sol.stopOnLineId AS stopOnLineId,
                       st.stationId AS stationId, st.nameEn AS stationNameEn, st.nameAr AS stationNameAr,
                       st.location.latitude AS lat, st.location.longitude AS lon, st.status AS stationStatus,
                       l.lineId AS lineId, l.nameEn AS lineNameEn, l.nameAr AS lineNameAr,
                       l.badge AS lineBadge, l.color AS lineColor, l.mode AS lineMode, l.status AS lineStatus,
                       toFloat(hops) AS totalCost
                ORDER BY idx
                """.formatted(MAX_HOPS);

        var steps = neo4j.query(cypher)
                .bindAll(Map.of("from", from, "to", to, "closedStops", List.copyOf(projection.closedStopIds())))
                .fetchAs(RowAndCost.class).mappedBy((ts, r) -> toRowAndCost(r))
                .all();
        return toResult(steps, Optimization.FEWEST_STOPS);
    }

    private static PathResult toResult(Collection<RowAndCost> steps, Optimization applied) {
        if (steps.isEmpty()) return new PathResult(List.of(), null, applied);
        var cost = steps.iterator().next().cost();
        return new PathResult(steps.stream().map(RowAndCost::step).toList(), cost, applied);
    }

    private PathResult findDijkstra(String from, String to, Optimization optimization, String weightProperty) {
        var cypher = """
                MATCH (fromS:Station {stationId: $from}), (toS:Station {stationId: $to})
                WHERE fromS.status = 'OPEN' AND toS.status = 'OPEN'
                MATCH (fromS)<-[:AT_STATION]-(sa:StopOnLine)
                MATCH (toS)<-[:AT_STATION]-(sb:StopOnLine)
                WITH collect(DISTINCT sa) AS sources, collect(DISTINCT sb) AS targets
                UNWIND sources AS sa
                UNWIND targets AS sb
                CALL gds.shortestPath.dijkstra.stream($graph, {
                  sourceNode: sa, targetNode: sb,
                  relationshipWeightProperty: $weight
                }) YIELD nodeIds, totalCost
                WITH nodeIds, totalCost
                ORDER BY totalCost ASC LIMIT 1
                UNWIND range(0, size(nodeIds)-1) AS idx
                WITH idx, nodeIds[idx] AS nid, totalCost
                MATCH (sol:StopOnLine) WHERE id(sol) = nid
                MATCH (sol)-[:AT_STATION]->(st:Station)
                MATCH (l:Line)-[:HAS_STOP]->(sol)
                RETURN idx, sol.stopOnLineId AS stopOnLineId,
                       st.stationId AS stationId, st.nameEn AS stationNameEn, st.nameAr AS stationNameAr,
                       st.location.latitude AS lat, st.location.longitude AS lon, st.status AS stationStatus,
                       l.lineId AS lineId, l.nameEn AS lineNameEn, l.nameAr AS lineNameAr,
                       l.badge AS lineBadge, l.color AS lineColor, l.mode AS lineMode, l.status AS lineStatus,
                       totalCost
                ORDER BY idx
                """;

        try {
            projection.refreshIfStationsChanged();
            var steps = neo4j.query(cypher)
                    .bindAll(Map.of(
                            "from", from, "to", to,
                            "graph", GraphProjectionService.GRAPH_NAME,
                            "weight", weightProperty))
                    .fetchAs(RowAndCost.class).mappedBy((ts, r) -> toRowAndCost(r))
                    .all();
            return toResult(steps, optimization);
        } catch (Exception e) {
            log.warn("GDS Dijkstra failed ({}): {}. Falling back to FEWEST_STOPS.", weightProperty, e.getMessage());
            projection.invalidate();
            return findFewestStops(from, to);
        }
    }

    private record RowAndCost(PathStep step, Double cost) {}

    private static RowAndCost toRowAndCost(Record r) {
        var station = new StationDto(
                r.get("stationId").asString(),
                r.get("stationNameEn").asString(),
                r.get("stationNameAr").asString(),
                r.get("lat").asDouble(),
                r.get("lon").asDouble(),
                r.get("stationStatus").asString(),
                List.of());
        var line = new LineRefDto(
                r.get("lineId").asString(),
                r.get("lineNameEn").asString(),
                r.get("lineNameAr").asString(),
                r.get("lineBadge").asString(),
                r.get("lineColor").asString(),
                r.get("lineMode").asString(),
                r.get("lineStatus").asString());
        return new RowAndCost(
                new PathStep(r.get("stopOnLineId").asString(), station, line),
                r.get("totalCost").isNull() ? null : r.get("totalCost").asDouble());
    }

    public List<PathStep> dedupeConsecutiveStations(List<PathStep> steps) {
        var out = new ArrayList<PathStep>(steps.size());
        PathStep previous = null;
        for (var s : steps) {
            if (previous != null
                    && previous.station().id().equals(s.station().id())
                    && previous.line().id().equals(s.line().id())) continue;
            out.add(s);
            previous = s;
        }
        return out;
    }
}
