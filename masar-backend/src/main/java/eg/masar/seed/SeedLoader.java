package eg.masar.seed;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.data.neo4j.core.Neo4jClient;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
@Order(2)
@RequiredArgsConstructor
public class SeedLoader implements CommandLineRunner {

    private final Neo4jClient neo4j;

    @Override
    public void run(String... args) {
        long count = neo4j.query("MATCH (s:Station) RETURN count(s) AS c")
                .fetchAs(Long.class).mappedBy((ts, r) -> r.get("c").asLong())
                .one().orElse(0L);
        log.info("Syncing sample Cairo network (DataSource=SAMPLE, UNVERIFIED data); {} Station nodes before sync", count);
        createDataSource();
        createFareTables();
        for (var line : SampleNetwork.LINES) createLine(line);
        createInterchangeTransfers();
        removeStaleSampleStations();
        backfillMissingTimings();

        long after = neo4j.query("MATCH (s:Station) RETURN count(s) AS c")
                .fetchAs(Long.class).mappedBy((ts, r) -> r.get("c").asLong())
                .one().orElse(0L);
        log.info("Seed sync complete: {} stations present", after);
    }

    private void createDataSource() {
        neo4j.query("""
                MERGE (d:DataSource {name: $name})
                SET d.url = $url,
                    d.version = $version,
                    d.importedAt = datetime()
                """)
                .bindAll(Map.of(
                        "name", "SAMPLE",
                        "url", "frontend/src/mocks/network.ts",
                        "version", "dev-only"))
                .run();
    }

    private void createFareTables() {
        for (var ft : SampleNetwork.FARE_TABLES) {
            neo4j.query("""
                    MERGE (ft:FareTable {mode: $mode, version: $version})
                    SET ft.currency = 'EGP',
                        ft.effectiveFrom = date($effectiveFrom)
                    WITH ft
                    UNWIND $bands AS b
                    MERGE (ft)-[:HAS_BAND]->(:FareBand {maxStations: b.maxStations, priceEgp: b.priceEgp})
                    """)
                    .bindAll(Map.of(
                            "mode", ft.mode(),
                            "version", ft.version(),
                            "effectiveFrom", ft.effectiveFrom(),
                            "bands", ft.bands().stream().map(b -> Map.of(
                                    "maxStations", b.maxStations(),
                                    "priceEgp", b.priceEgp())).toList()))
                    .run();
        }
    }

    private void createLine(SampleNetwork.LineSeed line) {
        neo4j.query("""
                MERGE (l:Line {lineId: $lineId})
                SET l.nameEn = $nameEn,
                    l.nameAr = $nameAr,
                    l.badge = $badge,
                    l.color = $color,
                    l.mode = $mode,
                    l.status = $status,
                    l.headwaySec = $headwaySec
                WITH l
                MATCH (ft:FareTable {mode: $fareMode})
                MERGE (l)-[:USES_FARE]->(ft)
                """)
                .bindAll(Map.ofEntries(
                        Map.entry("lineId", line.lineId()),
                        Map.entry("nameEn", line.nameEn()),
                        Map.entry("nameAr", line.nameAr()),
                        Map.entry("badge", line.badge()),
                        Map.entry("color", line.color()),
                        Map.entry("mode", line.mode()),
                        Map.entry("status", line.status()),
                        Map.entry("headwaySec", LineTiming.headwaySec(line.lineId())),
                        Map.entry("fareMode", line.fareMode())))
                .run();

        var uniqueStopSequences = new LinkedHashMap<String, Map<String, Object>>();
        int seq = 0;
        for (var service : line.services()) {
            for (var row : service) {
                var stopId = SampleNetwork.stopOnLineId(line.lineId(), row.en());
                uniqueStopSequences.computeIfAbsent(stopId, id -> buildStopRow(line.lineId(), row, 0));
            }
        }
        seq = 0;
        for (var entry : uniqueStopSequences.entrySet()) entry.getValue().put("sequence", ++seq);

        if (!uniqueStopSequences.isEmpty()) {
            neo4j.query("""
                    MATCH (l:Line {lineId: $lineId})
                    UNWIND $stops AS stop
                    MERGE (st:Station {stationId: stop.stationId})
                      SET st.nameEn = stop.nameEn,
                          st.nameAr = stop.nameAr,
                          st.location = point({latitude: stop.lat, longitude: stop.lon}),
                          st.type = 'STATION',
                          st.status = 'OPEN'
                    WITH l, st, stop
                    MATCH (ds:DataSource {name: 'SAMPLE'})
                    MERGE (st)-[:SOURCED_FROM]->(ds)
                    MERGE (sol:StopOnLine {stopOnLineId: stop.stopOnLineId})
                      SET sol.sequence = stop.sequence
                    MERGE (l)-[:HAS_STOP]->(sol)
                    MERGE (sol)-[:AT_STATION]->(st)
                    """)
                    .bindAll(Map.of(
                            "lineId", line.lineId(),
                            "stops", new ArrayList<>(uniqueStopSequences.values())))
                    .run();
        }

        for (var service : line.services()) {
            var times = LineTiming.hopTravelTimesSec(line.lineId(), service);
            var distances = LineTiming.hopDistanceIntsM(service);
            var pairs = new ArrayList<Map<String, Object>>();
            for (int i = 0; i < times.size(); i++) {
                pairs.add(Map.of(
                        "from", SampleNetwork.stopOnLineId(line.lineId(), service.get(i).en()),
                        "to", SampleNetwork.stopOnLineId(line.lineId(), service.get(i + 1).en()),
                        "travelTimeSec", times.get(i),
                        "distanceM", distances.get(i)));
            }
            if (pairs.isEmpty()) continue;
            neo4j.query("""
                    UNWIND $pairs AS p
                    MATCH (a:StopOnLine {stopOnLineId: p.from}), (b:StopOnLine {stopOnLineId: p.to})
                    MERGE (a)-[fwd:NEXT]->(b)
                      SET fwd.travelTimeSec = p.travelTimeSec, fwd.distanceM = p.distanceM
                    MERGE (b)-[bwd:NEXT]->(a)
                      SET bwd.travelTimeSec = p.travelTimeSec, bwd.distanceM = p.distanceM
                    """)
                    .bindAll(Map.of("pairs", pairs))
                    .run();
        }
    }

    private Map<String, Object> buildStopRow(String lineId, SampleNetwork.StationRow row, int sequence) {
        var m = new HashMap<String, Object>();
        m.put("stationId", SampleNetwork.stationId(row.en()));
        m.put("stopOnLineId", SampleNetwork.stopOnLineId(lineId, row.en()));
        m.put("nameEn", row.en());
        m.put("nameAr", row.ar());
        m.put("lat", row.lat());
        m.put("lon", row.lon());
        m.put("sequence", sequence);
        return m;
    }

    private void createInterchangeTransfers() {
        neo4j.query("""
                MATCH (st:Station)<-[:AT_STATION]-(sol:StopOnLine)
                WITH st, collect(sol) AS stops
                WHERE size(stops) > 1
                UNWIND stops AS a
                UNWIND stops AS b
                WITH a, b WHERE elementId(a) < elementId(b)
                MERGE (a)-[fwd:TRANSFER_TO]->(b)
                  ON CREATE SET fwd.walkingTimeSec = $walkSec, fwd.accessible = null
                MERGE (b)-[bwd:TRANSFER_TO]->(a)
                  ON CREATE SET bwd.walkingTimeSec = $walkSec, bwd.accessible = null
                """)
                .bind(LineTiming.TRANSFER_WALK_SEC).to("walkSec")
                .run();
    }

    /** Remove stations and stops from an older sample network so renamed or dropped lines do not linger. */
    private void removeStaleSampleStations() {
        var stopOnLineIds = new ArrayList<String>();
        var stationIds = new ArrayList<String>();
        for (var line : SampleNetwork.LINES) {
            for (var service : line.services()) {
                for (var row : service) {
                    stopOnLineIds.add(SampleNetwork.stopOnLineId(line.lineId(), row.en()));
                    stationIds.add(SampleNetwork.stationId(row.en()));
                }
            }
        }
        neo4j.query("""
                MATCH (sol:StopOnLine)
                WHERE NOT sol.stopOnLineId IN $stopOnLineIds
                DETACH DELETE sol
                """)
                .bindAll(Map.of("stopOnLineIds", stopOnLineIds))
                .run();
        neo4j.query("""
                MATCH (s:Station)
                WHERE NOT s.stationId IN $stationIds
                DETACH DELETE s
                """)
                .bindAll(Map.of("stationIds", stationIds))
                .run();
    }

    /** Fill timing properties on a database that was seeded before travel times existed. */
    private void backfillMissingTimings() {
        neo4j.query("""
                UNWIND $headways AS h
                MATCH (l:Line {lineId: h.lineId})
                SET l.headwaySec = h.headwaySec
                """)
                .bindAll(Map.of("headways", SampleNetwork.LINES.stream()
                        .map(l -> Map.of("lineId", l.lineId(), "headwaySec", (Object) LineTiming.headwaySec(l.lineId())))
                        .toList()))
                .run();

        var missing = neo4j.query("""
                MATCH (a:StopOnLine)-[r:NEXT]->(b:StopOnLine)-[:AT_STATION]->(sb:Station),
                      (a)-[:AT_STATION]->(sa:Station)
                WHERE r.travelTimeSec IS NULL AND sa.location IS NOT NULL AND sb.location IS NOT NULL
                RETURN elementId(r) AS relId, point.distance(sa.location, sb.location) AS metres
                """)
                .fetch().all();
        var updates = missing.stream()
                .map(row -> {
                    double metres = ((Number) row.get("metres")).doubleValue();
                    return Map.of(
                            "relId", (String) row.get("relId"),
                            "travelTimeSec", (Object) LineTiming.estimateFromMetres(metres),
                            "distanceM", (int) Math.round(metres));
                })
                .toList();
        if (!updates.isEmpty()) {
            neo4j.query("""
                    UNWIND $updates AS u
                    MATCH ()-[r:NEXT]->()
                    WHERE elementId(r) = u.relId
                    SET r.travelTimeSec = u.travelTimeSec, r.distanceM = u.distanceM
                    """)
                    .bindAll(Map.of("updates", updates))
                    .run();
        }

        neo4j.query("""
                MATCH ()-[r:TRANSFER_TO]->()
                WHERE r.walkingTimeSec IS NULL
                SET r.walkingTimeSec = $walkSec
                """)
                .bind(LineTiming.TRANSFER_WALK_SEC).to("walkSec")
                .run();
    }
}
