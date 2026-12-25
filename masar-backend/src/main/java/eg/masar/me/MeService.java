package eg.masar.me;

import eg.masar.common.ApiException;
import eg.masar.common.ErrorCode;
import eg.masar.me.dto.RecentSearchDto;
import eg.masar.me.dto.SavedRouteDto;
import eg.masar.station.StationQueryService;
import eg.masar.station.dto.StationDto;
import lombok.RequiredArgsConstructor;
import org.springframework.data.neo4j.core.Neo4jClient;
import org.springframework.stereotype.Service;

import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class MeService {

    private static final int MAX_RECENT = 20;

    private final Neo4jClient neo4j;
    private final StationQueryService stationQueryService;

    public List<StationDto> listFavorites(String userId) {
        var ids = neo4j.query("""
                MATCH (:User {userId: $uid})-[:FAVORITE]->(s:Station)
                RETURN s.stationId AS id
                ORDER BY s.nameEn ASC
                """)
                .bind(userId).to("uid")
                .fetch().all().stream()
                .map(row -> (String) row.get("id"))
                .toList();
        return stationQueryService.loadByIds(ids);
    }

    public void addFavorite(String userId, String stationId) {
        ensureStationExists(stationId);
        neo4j.query("""
                MATCH (u:User {userId: $uid}), (s:Station {stationId: $sid})
                MERGE (u)-[r:FAVORITE]->(s)
                  ON CREATE SET r.addedAt = datetime()
                """)
                .bindAll(Map.of("uid", userId, "sid", stationId))
                .run();
    }

    public void removeFavorite(String userId, String stationId) {
        neo4j.query("""
                MATCH (:User {userId: $uid})-[r:FAVORITE]->(:Station {stationId: $sid})
                DELETE r
                """)
                .bindAll(Map.of("uid", userId, "sid", stationId))
                .run();
    }

    public List<SavedRouteDto> listSavedRoutes(String userId) {
        return neo4j.query("""
                MATCH (:User {userId: $uid})-[saved:SAVED]->(r:Route)
                OPTIONAL MATCH (t:TripSearch)-[:RESULTED_IN]->(r)
                OPTIONAL MATCH (t)-[:FROM]->(fromS:Station)
                OPTIONAL MATCH (t)-[:TO]->(toS:Station)
                RETURN r.routeId AS routeId, saved.name AS name,
                       r.durationSec AS durationSec, r.stopCount AS stopCount,
                       r.transferCount AS transferCount, r.estimateType AS estimateType,
                       r.fareEgp AS fareEgp, saved.savedAt AS savedAt,
                       fromS.stationId AS fromStationId, toS.stationId AS toStationId
                ORDER BY saved.savedAt DESC
                """)
                .bind(userId).to("uid")
                .fetch().all().stream()
                .map(MeService::toSavedRoute)
                .toList();
    }

    public void saveRoute(String userId, String routeId, String name) {
        var updated = neo4j.query("""
                MATCH (u:User {userId: $uid}), (r:Route {routeId: $rid})
                MERGE (u)-[s:SAVED]->(r)
                  ON CREATE SET s.savedAt = datetime(), s.name = $name
                  ON MATCH  SET s.name = coalesce($name, s.name)
                RETURN count(s) AS saved
                """)
                .bindAll(Map.of("uid", userId, "rid", routeId, "name", name == null ? "" : name))
                .fetchAs(Long.class).mappedBy((ts, r) -> r.get("saved").asLong())
                .one().orElse(0L);
        if (updated == 0) throw ApiException.notFound(ErrorCode.NO_ROUTE, "Route not found: " + routeId);
    }

    public void removeSavedRoute(String userId, String routeId) {
        neo4j.query("""
                MATCH (:User {userId: $uid})-[s:SAVED]->(:Route {routeId: $rid})
                DELETE s
                """)
                .bindAll(Map.of("uid", userId, "rid", routeId))
                .run();
    }

    public List<RecentSearchDto> listRecentSearches(String userId) {
        return neo4j.query("""
                MATCH (:User {userId: $uid})-[:SEARCHED]->(t:TripSearch)
                OPTIONAL MATCH (t)-[:FROM]->(fromS:Station)
                OPTIONAL MATCH (t)-[:TO]->(toS:Station)
                RETURN t.searchId AS searchId, t.at AS at, t.optimization AS optimization,
                       t.originMethod AS originMethod,
                       fromS.stationId AS fromStationId, fromS.nameEn AS fromNameEn, fromS.nameAr AS fromNameAr,
                       toS.stationId AS toStationId, toS.nameEn AS toNameEn, toS.nameAr AS toNameAr
                ORDER BY t.at DESC
                LIMIT $limit
                """)
                .bindAll(Map.of("uid", userId, "limit", MAX_RECENT))
                .fetch().all().stream()
                .map(row -> new RecentSearchDto(
                        (String) row.get("searchId"),
                        row.get("at") == null ? null : ((java.time.ZonedDateTime) row.get("at")).toInstant(),
                        (String) row.get("optimization"),
                        (String) row.get("originMethod"),
                        (String) row.get("fromStationId"),
                        (String) row.get("fromNameEn"),
                        (String) row.get("fromNameAr"),
                        (String) row.get("toStationId"),
                        (String) row.get("toNameEn"),
                        (String) row.get("toNameAr")))
                .toList();
    }

    private void ensureStationExists(String stationId) {
        var exists = neo4j.query("MATCH (s:Station {stationId: $sid}) RETURN count(s) AS c")
                .bind(stationId).to("sid")
                .fetchAs(Long.class).mappedBy((ts, r) -> r.get("c").asLong())
                .one().orElse(0L) > 0;
        if (!exists) throw ApiException.notFound(ErrorCode.STATION_NOT_FOUND, "Station not found: " + stationId);
    }

    private static SavedRouteDto toSavedRoute(Map<String, Object> row) {
        return new SavedRouteDto(
                (String) row.get("routeId"),
                (String) row.get("name"),
                row.get("durationSec") == null ? null : ((Number) row.get("durationSec")).intValue(),
                row.get("stopCount") == null ? null : ((Number) row.get("stopCount")).intValue(),
                row.get("transferCount") == null ? null : ((Number) row.get("transferCount")).intValue(),
                (String) row.get("estimateType"),
                row.get("fareEgp") == null ? null : ((Number) row.get("fareEgp")).intValue(),
                row.get("savedAt") == null ? null : ((java.time.ZonedDateTime) row.get("savedAt")).toInstant().atOffset(ZoneOffset.UTC).toInstant(),
                (String) row.get("fromStationId"),
                (String) row.get("toStationId"));
    }
}
