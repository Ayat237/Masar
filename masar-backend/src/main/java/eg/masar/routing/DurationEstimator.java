package eg.masar.routing;

import eg.masar.routing.dto.RouteLegDto;
import lombok.RequiredArgsConstructor;
import org.springframework.data.neo4j.core.Neo4jClient;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Computes journey duration from the graph's timing properties:
 * ride time on NEXT edges, interchange walking time on TRANSFER_TO edges, and
 * average platform wait (half the line's headway) for each boarding.
 *
 * <p>Any missing value makes the estimate unavailable rather than inventing one.
 */
@Component
@RequiredArgsConstructor
public class DurationEstimator {

    private final Neo4jClient neo4j;

    public record Estimate(Integer durationSec, String estimateType) {
        public static final Estimate UNAVAILABLE = new Estimate(null, "TOPOLOGY_ONLY");
    }

    public Estimate estimate(List<PathStep> dedupedPath, List<RouteLegDto> legs) {
        if (dedupedPath == null || dedupedPath.size() < 2 || legs == null || legs.isEmpty()) {
            return Estimate.UNAVAILABLE;
        }

        var pairs = new ArrayList<Map<String, Object>>();
        for (int i = 1; i < dedupedPath.size(); i++) {
            pairs.add(Map.of(
                    "idx", i - 1,
                    "from", dedupedPath.get(i - 1).stopOnLineId(),
                    "to", dedupedPath.get(i).stopOnLineId()));
        }
        var edgeRows = neo4j.query("""
                UNWIND $pairs AS p
                MATCH (a:StopOnLine {stopOnLineId: p.from})-[r:NEXT|TRANSFER_TO]->(b:StopOnLine {stopOnLineId: p.to})
                RETURN p.idx AS idx, coalesce(r.travelTimeSec, r.walkingTimeSec) AS sec
                """)
                .bindAll(Map.of("pairs", pairs))
                .fetchAs(EdgeSec.class)
                .mappedBy((ts, r) -> new EdgeSec(
                        r.get("idx").asInt(),
                        r.get("sec").isNull() ? null : (int) Math.round(r.get("sec").asDouble())))
                .all();

        var edgeSecs = new ArrayList<Integer>(pairs.size());
        for (int i = 0; i < pairs.size(); i++) edgeSecs.add(null);
        for (var row : edgeRows) {
            if (row.idx() >= 0 && row.idx() < edgeSecs.size()) edgeSecs.set(row.idx(), row.sec());
        }

        var lineIds = legs.stream().map(l -> l.line().id()).distinct().toList();
        var headwayRows = neo4j.query("""
                UNWIND $lineIds AS lid
                MATCH (l:Line {lineId: lid})
                RETURN l.lineId AS lineId, l.headwaySec AS headwaySec
                """)
                .bindAll(Map.of("lineIds", lineIds))
                .fetchAs(Headway.class)
                .mappedBy((ts, r) -> new Headway(
                        r.get("lineId").asString(),
                        r.get("headwaySec").isNull() ? null : r.get("headwaySec").asInt()))
                .all();
        Map<String, Integer> headways = new HashMap<>();
        for (var row : headwayRows) {
            if (row.headwaySec() != null) headways.put(row.lineId(), row.headwaySec());
        }
        var waitSecs = legs.stream().map(l -> headways.get(l.line().id())).toList();

        return compute(edgeSecs, waitSecs);
    }

    private record EdgeSec(int idx, Integer sec) {}

    private record Headway(String lineId, Integer headwaySec) {}

    /** Pure calculation, separated so it can be tested without a database. */
    static Estimate compute(List<Integer> edgeSecs, List<Integer> headwaySecs) {
        if (edgeSecs.isEmpty() || headwaySecs.isEmpty()
                || edgeSecs.stream().anyMatch(Objects::isNull)
                || headwaySecs.stream().anyMatch(Objects::isNull)) {
            return Estimate.UNAVAILABLE;
        }
        int rideAndWalk = edgeSecs.stream().mapToInt(Integer::intValue).sum();
        int wait = headwaySecs.stream().mapToInt(h -> (int) Math.round(h / 2.0)).sum();
        return new Estimate(rideAndWalk + wait, "ESTIMATED");
    }
}
