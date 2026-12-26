package eg.masar.routing;

import eg.masar.routing.dto.FareDto;
import eg.masar.routing.dto.Optimization;
import eg.masar.routing.dto.OriginMethod;
import eg.masar.routing.dto.RouteLegDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.neo4j.core.Neo4jClient;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
public class UsageRecorder {

    private static final int DEDUPE_WINDOW_MINUTES = 10;

    private final Neo4jClient neo4j;

    public String record(String fromStationId,
                         String toStationId,
                         Optimization optimization,
                         OriginMethod originMethod,
                         String userId,
                         String sessionId,
                         String requestId,
                         List<RouteLegDto> legs,
                         Integer durationSec,
                         int stopCount,
                         int transferCount,
                         String estimateType,
                         FareDto fare) {
        try {
            if (requestId != null && !requestId.isBlank()) {
                var existing = findExistingRouteId(requestId);
                if (existing != null) {
                    log.debug("Dedupe hit for requestId={}", requestId);
                    return existing;
                }
            }

            var searchId = UUID.randomUUID().toString();
            var routeId = UUID.randomUUID().toString();
            boolean authenticated = userId != null && !userId.isBlank();
            var effectiveSessionId = authenticated ? null
                    : (sessionId == null || sessionId.isBlank() ? "anon-" + UUID.randomUUID() : sessionId);

            var passThroughStations = new LinkedHashSet<String>();
            passThroughStations.add(fromStationId);
            for (var leg : legs) for (var st : leg.stops()) passThroughStations.add(st.id());
            passThroughStations.add(toStationId);

            var lineIds = legs.stream().map(l -> l.line().id()).distinct().toList();

            var params = new HashMap<String, Object>();
            params.put("userId", userId == null ? "" : userId);
            params.put("sessionId", effectiveSessionId == null ? "" : effectiveSessionId);
            params.put("searchId", searchId);
            params.put("requestId", requestId == null ? "" : requestId);
            params.put("optimization", optimization.name());
            params.put("originMethod", originMethod == null ? "MANUAL" : originMethod.name());
            params.put("fromId", fromStationId);
            params.put("toId", toStationId);
            params.put("routeId", routeId);
            params.put("durationSec", durationSec);
            params.put("stopCount", stopCount);
            params.put("transferCount", transferCount);
            params.put("estimateType", estimateType);
            params.put("fareEgp", fare == null ? null : fare.total());
            params.put("passStations", passThroughStations.stream().toList());
            params.put("lineIds", lineIds);

            var searcherClause = authenticated
                    ? "MATCH (searcher:User {userId: $userId})"
                    : "MERGE (searcher:AnonymousSession {sessionId: $sessionId}) ON CREATE SET searcher.startedAt = datetime()";

            neo4j.query("""
                    %s
                    CREATE (t:TripSearch {
                      searchId: $searchId,
                      requestId: $requestId,
                      at: datetime(),
                      optimization: $optimization,
                      originMethod: $originMethod,
                      hour: datetime().hour,
                      dayOfWeek: datetime().dayOfWeek
                    })
                    CREATE (searcher)-[:SEARCHED]->(t)
                    WITH t
                    MATCH (fromS:Station {stationId: $fromId})
                    MATCH (toS:Station {stationId: $toId})
                    CREATE (t)-[:FROM]->(fromS)
                    CREATE (t)-[:TO]->(toS)
                    CREATE (r:Route {
                      routeId: $routeId,
                      durationSec: $durationSec,
                      stopCount: $stopCount,
                      transferCount: $transferCount,
                      estimateType: $estimateType,
                      fareEgp: $fareEgp
                    })
                    CREATE (t)-[:RESULTED_IN]->(r)
                    WITH r
                    UNWIND range(0, size($passStations)-1) AS idx
                    MATCH (s:Station {stationId: $passStations[idx]})
                    CREATE (r)-[:PASSES_THROUGH {order: idx}]->(s)
                    WITH DISTINCT r
                    UNWIND $lineIds AS lid
                    MATCH (l:Line {lineId: lid})
                    CREATE (r)-[:USES_LINE]->(l)
                    """.formatted(searcherClause))
                    .bindAll(params).run();

            if (authenticated) incrementUsesStation(userId, passThroughStations);
            return routeId;
        } catch (Exception e) {
            log.warn("Failed to record TripSearch (non-fatal): {}", e.getMessage());
            return null;
        }
    }

    private void incrementUsesStation(String userId, java.util.Set<String> stationIds) {
        neo4j.query("""
                MATCH (u:User {userId: $uid})
                UNWIND $ids AS sid
                MATCH (s:Station {stationId: sid})
                MERGE (u)-[r:USES_STATION]->(s)
                  ON CREATE SET r.count = 1, r.lastUsedAt = datetime()
                  ON MATCH  SET r.count = r.count + 1, r.lastUsedAt = datetime()
                """)
                .bindAll(Map.of("uid", userId, "ids", stationIds.stream().toList()))
                .run();
    }

    private String findExistingRouteId(String requestId) {
        var opt = neo4j.query("""
                MATCH (t:TripSearch {requestId: $requestId})-[:RESULTED_IN]->(r:Route)
                WHERE t.at >= datetime() - duration({minutes: $window})
                RETURN r.routeId AS routeId LIMIT 1
                """)
                .bindAll(Map.of("requestId", requestId, "window", DEDUPE_WINDOW_MINUTES))
                .fetch().one();
        return opt.map(row -> (String) row.get("routeId")).orElse(null);
    }
}
