package eg.masar.assistant;

import eg.masar.assistant.dto.PlaceDto;
import lombok.RequiredArgsConstructor;
import org.neo4j.driver.Value;
import org.springframework.data.neo4j.core.Neo4jClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Reads the landmarks that graphrag/load.py puts in Neo4j. Every query is fixed and read-only. */
@Repository
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PlaceSearch {

    /** Each condition is optional. {@code vector} may be null when no ranking by meaning is needed. */
    record Filter(String near, String direct, String line, String placeId, String kind) {
        static final Filter NONE = new Filter(null, null, null, null, null);

        static Filter place(String placeId) {
            return new Filter(null, null, null, placeId, null);
        }

        static Filter kind(String kind) {
            return new Filter(null, null, null, null, kind);
        }

        boolean isEmpty() {
            return equals(NONE);
        }
    }

    /** @param facts what Gemini may read about this place */
    record Found(PlaceDto place, double score, Map<String, Object> facts) {}

    private final Neo4jClient neo4j;

    /** The graph keeps the places that fit, then the vectors rank them by meaning, then the graph adds stations and sources. */
    List<Found> find(Filter filter, List<Double> vector, String language, int limit) {
        var params = new HashMap<String, Object>();
        params.put("nearStation", filter.near());
        params.put("fromStation", filter.direct());
        params.put("line", filter.line());
        params.put("place", filter.placeId());
        params.put("kind", filter.kind());
        params.put("question", vector);
        params.put("language", language);
        params.put("limit", limit);
        return List.copyOf(neo4j.query("""
                MATCH (c:Chunk)-[:ABOUT]->(l:Landmark)
                WHERE ($place IS NULL OR l.landmarkId = $place)
                  AND ($kind IS NULL OR l.category = $kind OR toLower(l.nameEn) CONTAINS $kind)
                  AND ($nearStation IS NULL OR EXISTS { (:Station {stationId: $nearStation})-[:NEAR]->(l) })
                  AND ($line IS NULL OR EXISTS {
                        (:Line {lineId: $line})-[:HAS_STOP]->(:StopOnLine)-[:AT_STATION]->(:Station)-[:NEAR]->(l) })
                  AND ($fromStation IS NULL OR EXISTS {
                        MATCH (:Station {stationId: $fromStation})<-[:AT_STATION]-(:StopOnLine)<-[:HAS_STOP]-(:Line)
                              -[:HAS_STOP]->(:StopOnLine)-[:AT_STATION]->(:Station {status: 'OPEN'})-[:NEAR]->(l) })
                WITH l, max(CASE WHEN $question IS NULL THEN 0.0
                                 ELSE vector.similarity.cosine(c.embedding, $question) END) AS score
                ORDER BY score DESC LIMIT $limit
                MATCH (l)<-[n:NEAR]-(s:Station)<-[:AT_STATION]-(:StopOnLine)<-[:HAS_STOP]-(line:Line)
                WITH l, score, s, n, collect(DISTINCT line) AS lines
                // Offer only stations that fit the question, not a closer one on another line.
                WHERE ($line IS NULL OR any(x IN lines WHERE x.lineId = $line))
                  AND ($fromStation IS NULL OR EXISTS {
                        MATCH (:Station {stationId: $fromStation})<-[:AT_STATION]-(:StopOnLine)<-[:HAS_STOP]-(x:Line)
                        WHERE x IN lines })
                WITH l, score, s, n, lines ORDER BY n.distanceM
                WITH l, score, collect({id: s.stationId, station: s.nameEn, stationAr: s.nameAr, status: s.status,
                     lines: [x IN lines | x.nameEn], straightLineM: n.distanceM, recommended: coalesce(n.main, false)}) AS stations
                MATCH (t:Chunk {language: $language})-[:ABOUT]->(l)
                RETURN l.landmarkId AS id, l.nameEn AS nameEn, l.nameAr AS nameAr, score, t.text AS text, stations,
                       l.visitorStatus AS visitorStatus, l.statusCheckedOn AS statusCheckedOn,
                       [(l)-[:SOURCED_FROM]->(d:Document) | {title: d.title, url: d.url}] AS sources
                ORDER BY score DESC
                """).bindAll(params).fetchAs(Found.class).mappedBy((ts, r) -> toFound(r.asMap(v -> v))).all());
    }

    /** Names people may use in a question. A landmark leads to its recommended station. */
    List<QuestionReader.Name> names() {
        return List.copyOf(neo4j.query("""
                MATCH (s:Station)
                RETURN s.stationId AS stationId, null AS placeId, false AS closed, s.nameEn AS en, s.nameAr AS ar
                UNION ALL
                MATCH (s:Station)-[:NEAR {main: true}]->(l:Landmark)
                RETURN s.stationId AS stationId, l.landmarkId AS placeId, l.visitorStatus IS NOT NULL AS closed,
                       l.nameEn AS en, l.nameAr AS ar
                """).fetchAs(QuestionReader.Name.class)
                .mappedBy((ts, r) -> new QuestionReader.Name(r.get("stationId").asString(), r.get("placeId").asString(null),
                        r.get("closed").asBoolean(), r.get("en").asString(), r.get("ar").asString())).all());
    }

    private static Found toFound(Map<String, Value> row) {
        var stations = row.get("stations").asList(Value::asMap);
        var main = stations.stream().filter(s -> Boolean.TRUE.equals(s.get("recommended"))).findFirst().orElse(stations.getFirst());
        var place = new PlaceDto(
                row.get("id").asString(), row.get("nameEn").asString(), row.get("nameAr").asString(),
                row.get("visitorStatus").asString(null), row.get("statusCheckedOn").asString(null),
                new PlaceDto.PlaceStation((String) main.get("id"), (String) main.get("station"), (String) main.get("stationAr")),
                ((Long) main.get("straightLineM")).intValue(),
                row.get("sources").asList(s -> new PlaceDto.Source(s.get("title").asString(), s.get("url").asString())));

        var facts = new HashMap<String, Object>(Map.of("id", place.id(), "nameEn", place.nameEn(), "nameAr", place.nameAr(),
                "text", row.get("text").asString(), "stations", stations));
        if (place.visitorStatus() != null) {
            facts.put("visitorStatus", place.visitorStatus());
            facts.put("statusCheckedOn", place.statusCheckedOn());
        }
        return new Found(place, row.get("score").asDouble(), facts);
    }
}
