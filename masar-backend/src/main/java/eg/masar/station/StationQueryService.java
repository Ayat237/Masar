package eg.masar.station;

import eg.masar.common.ApiException;
import eg.masar.common.ErrorCode;
import eg.masar.line.dto.LineRefDto;
import eg.masar.station.dto.NearbyStationDto;
import eg.masar.station.dto.StationDto;
import lombok.RequiredArgsConstructor;
import org.neo4j.driver.Record;
import org.neo4j.driver.Value;
import org.springframework.data.neo4j.core.Neo4jClient;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class StationQueryService {

    private static final int DEFAULT_LIST_LIMIT = 100;
    private static final int MAX_LIST_LIMIT = 500;
    private static final String STATION_PROJECTION = """
            s.stationId AS id,
            s.nameEn AS nameEn,
            s.nameAr AS nameAr,
            s.location.latitude AS lat,
            s.location.longitude AS lon,
            s.status AS status,
            [ln IN collect(DISTINCT l) WHERE ln IS NOT NULL |
                {id: ln.lineId, nameEn: ln.nameEn, nameAr: ln.nameAr,
                 badge: ln.badge, color: ln.color, mode: ln.mode, status: ln.status}] AS lines
            """;

    private final Neo4jClient neo4j;

    public List<StationDto> list(String query, String mode, Integer limit) {
        int cap = Math.min(limit == null ? DEFAULT_LIST_LIMIT : Math.max(1, limit), MAX_LIST_LIMIT);
        boolean hasQuery = query != null && !query.isBlank();
        boolean hasMode = mode != null && !mode.isBlank();

        if (hasQuery) return searchByName(query.trim(), hasMode ? mode : null, cap);

        var cypher = """
                MATCH (s:Station)
                %s
                OPTIONAL MATCH (s)<-[:AT_STATION]-(:StopOnLine)<-[:HAS_STOP]-(l:Line)
                WITH s, l
                RETURN %s
                ORDER BY s.nameEn ASC
                LIMIT $limit
                """.formatted(
                hasMode ? "WHERE EXISTS { MATCH (s)<-[:AT_STATION]-(:StopOnLine)<-[:HAS_STOP]-(lm:Line {mode: $mode}) }" : "",
                STATION_PROJECTION);

        var params = hasMode
                ? Map.<String, Object>of("limit", cap, "mode", mode)
                : Map.<String, Object>of("limit", cap);

        return neo4j.query(cypher).bindAll(params).fetchAs(StationDto.class)
                .mappedBy((ts, r) -> toStation(r)).all().stream().toList();
    }

    private List<StationDto> searchByName(String query, String mode, int limit) {
        var sanitized = sanitizeLuceneQuery(query);
        var cypher = """
                CALL db.index.fulltext.queryNodes('station_names', $query) YIELD node AS s, score
                %s
                OPTIONAL MATCH (s)<-[:AT_STATION]-(:StopOnLine)<-[:HAS_STOP]-(l:Line)
                WITH s, score, l
                RETURN %s, score
                ORDER BY score DESC, s.nameEn ASC
                LIMIT $limit
                """.formatted(
                mode != null ? "WHERE EXISTS { MATCH (s)<-[:AT_STATION]-(:StopOnLine)<-[:HAS_STOP]-(lm:Line {mode: $mode}) }" : "",
                STATION_PROJECTION);

        var params = mode != null
                ? Map.<String, Object>of("query", sanitized, "mode", mode, "limit", limit)
                : Map.<String, Object>of("query", sanitized, "limit", limit);

        return neo4j.query(cypher).bindAll(params).fetchAs(StationDto.class)
                .mappedBy((ts, r) -> toStation(r)).all().stream().toList();
    }

    public StationDto findById(String stationId) {
        var cypher = """
                MATCH (s:Station {stationId: $id})
                OPTIONAL MATCH (s)<-[:AT_STATION]-(:StopOnLine)<-[:HAS_STOP]-(l:Line)
                WITH s, l
                RETURN %s
                """.formatted(STATION_PROJECTION);
        return neo4j.query(cypher).bind(stationId).to("id")
                .fetchAs(StationDto.class).mappedBy((ts, r) -> toStation(r))
                .one()
                .orElseThrow(() -> ApiException.notFound(ErrorCode.STATION_NOT_FOUND, "Station not found: " + stationId));
    }

    public List<StationDto> loadByIds(List<String> ids) {
        if (ids == null || ids.isEmpty()) return List.of();
        var cypher = """
                UNWIND $ids AS stationId
                MATCH (s:Station {stationId: stationId})
                OPTIONAL MATCH (s)<-[:AT_STATION]-(:StopOnLine)<-[:HAS_STOP]-(l:Line)
                WITH s, l
                RETURN %s
                """.formatted(STATION_PROJECTION);
        return neo4j.query(cypher).bind(ids).to("ids")
                .fetchAs(StationDto.class).mappedBy((ts, r) -> toStation(r))
                .all().stream().toList();
    }

    public List<NearbyStationDto> findNearby(double lat, double lon, int limit) {
        var cypher = """
                WITH point({latitude: $lat, longitude: $lon}) AS me
                MATCH (s:Station {status: 'OPEN'})
                WITH s, point.distance(s.location, me) AS meters
                ORDER BY meters ASC LIMIT $limit
                OPTIONAL MATCH (s)<-[:AT_STATION]-(:StopOnLine)<-[:HAS_STOP]-(l:Line)
                WITH s, meters, l
                RETURN %s, toInteger(round(meters)) AS distanceM
                ORDER BY meters ASC
                """.formatted(STATION_PROJECTION);
        return neo4j.query(cypher)
                .bindAll(Map.of("lat", lat, "lon", lon, "limit", limit))
                .fetchAs(NearbyStationDto.class).mappedBy((ts, r) -> toNearby(r))
                .all().stream().toList();
    }

    private static StationDto toStation(Record r) {
        return new StationDto(
                r.get("id").asString(),
                r.get("nameEn").asString(),
                r.get("nameAr").asString(),
                r.get("lat").asDouble(),
                r.get("lon").asDouble(),
                r.get("status").asString(),
                toLineRefs(r.get("lines")));
    }

    private static NearbyStationDto toNearby(Record r) {
        return new NearbyStationDto(
                r.get("id").asString(),
                r.get("nameEn").asString(),
                r.get("nameAr").asString(),
                r.get("lat").asDouble(),
                r.get("lon").asDouble(),
                r.get("status").asString(),
                toLineRefs(r.get("lines")),
                r.get("distanceM").asLong());
    }

    private static List<LineRefDto> toLineRefs(Value lines) {
        if (lines == null || lines.isNull()) return Collections.emptyList();
        return lines.asList(v -> {
            var m = v.asMap();
            return new LineRefDto(
                    (String) m.get("id"),
                    (String) m.get("nameEn"),
                    (String) m.get("nameAr"),
                    (String) m.get("badge"),
                    (String) m.get("color"),
                    (String) m.get("mode"),
                    (String) m.get("status"));
        });
    }

    /** Keep Lucene operators out of user input; add trailing fuzzy for tolerance. */
    private static String sanitizeLuceneQuery(String input) {
        var escaped = input.replaceAll("([+\\-!(){}\\[\\]^\"~*?:\\\\/|&]|&&|\\|\\|)", "\\\\$1");
        return escaped + "~";
    }
}
