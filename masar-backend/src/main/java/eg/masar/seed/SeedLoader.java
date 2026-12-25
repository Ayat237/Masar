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
        if (count > 0) {
            log.info("Skipping seed: {} Station nodes already exist", count);
            return;
        }

        log.info("Seeding sample Cairo network (DataSource=SAMPLE, UNVERIFIED data)");
        createDataSource();
        createFareTables();
        for (var line : SampleNetwork.LINES) createLine(line);
        createInterchangeTransfers();

        long after = neo4j.query("MATCH (s:Station) RETURN count(s) AS c")
                .fetchAs(Long.class).mappedBy((ts, r) -> r.get("c").asLong())
                .one().orElse(0L);
        log.info("Seed complete: {} stations loaded", after);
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
                    CREATE (ft)-[:HAS_BAND]->(:FareBand {maxStations: b.maxStations, priceEgp: b.priceEgp})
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
                    l.status = $status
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
                      ON CREATE SET st.nameEn = stop.nameEn,
                                    st.nameAr = stop.nameAr,
                                    st.location = point({latitude: stop.lat, longitude: stop.lon}),
                                    st.type = 'STATION',
                                    st.status = 'OPEN'
                    WITH l, st, stop
                    MATCH (ds:DataSource {name: 'SAMPLE'})
                    MERGE (st)-[:SOURCED_FROM]->(ds)
                    MERGE (sol:StopOnLine {stopOnLineId: stop.stopOnLineId})
                      ON CREATE SET sol.sequence = stop.sequence
                    MERGE (l)-[:HAS_STOP]->(sol)
                    MERGE (sol)-[:AT_STATION]->(st)
                    """)
                    .bindAll(Map.of(
                            "lineId", line.lineId(),
                            "stops", new ArrayList<>(uniqueStopSequences.values())))
                    .run();
        }

        for (var service : line.services()) {
            var pairs = new ArrayList<Map<String, String>>();
            for (int i = 0; i < service.size() - 1; i++) {
                pairs.add(Map.of(
                        "from", SampleNetwork.stopOnLineId(line.lineId(), service.get(i).en()),
                        "to", SampleNetwork.stopOnLineId(line.lineId(), service.get(i + 1).en())));
            }
            if (pairs.isEmpty()) continue;
            neo4j.query("""
                    UNWIND $pairs AS p
                    MATCH (a:StopOnLine {stopOnLineId: p.from}), (b:StopOnLine {stopOnLineId: p.to})
                    MERGE (a)-[fwd:NEXT]->(b)
                      ON CREATE SET fwd.travelTimeSec = null, fwd.distanceM = null
                    MERGE (b)-[bwd:NEXT]->(a)
                      ON CREATE SET bwd.travelTimeSec = null, bwd.distanceM = null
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
                  ON CREATE SET fwd.walkingTimeSec = null, fwd.accessible = null
                MERGE (b)-[bwd:TRANSFER_TO]->(a)
                  ON CREATE SET bwd.walkingTimeSec = null, bwd.accessible = null
                """).run();
    }
}
