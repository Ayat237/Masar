package eg.masar.routing;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.data.neo4j.core.Neo4jClient;
import org.springframework.stereotype.Component;

import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Component
@Order(3)
@RequiredArgsConstructor
public class GraphProjectionService implements CommandLineRunner {

    public static final String GRAPH_NAME = "masar_transit";
    public static final String WEIGHT_FAST = "fastWeight";
    public static final String WEIGHT_TRANSFER = "transferWeight";

    private final Neo4jClient neo4j;

    /** Closed stops when the graph was last projected; null means it must be projected again. */
    private Set<String> projectedClosedStops;

    @Override
    public void run(String... args) {
        try {
            reproject();
        } catch (Exception e) {
            log.warn("GDS graph projection failed — FASTEST and FEWEST_TRANSFERS will fall back to Cypher. Reason: {}",
                    e.getMessage());
        }
    }

    /** Stops at stations that are not OPEN. No route may use them. */
    public Set<String> closedStopIds() {
        return neo4j.query("""
                MATCH (x:StopOnLine)-[:AT_STATION]->(s:Station)
                WHERE coalesce(s.status, 'UNKNOWN') <> 'OPEN'
                RETURN x.stopOnLineId AS id
                """)
                .fetchAs(String.class).mappedBy((ts, r) -> r.get("id").asString())
                .all().stream().collect(Collectors.toSet());
    }

    /** The projected graph is a copy in memory, so rebuild it when a station has opened or closed. */
    public synchronized void refreshIfStationsChanged() {
        if (!closedStopIds().equals(projectedClosedStops)) reproject();
    }

    /** Call after a failed query, for example when Neo4j restarted and lost the in-memory graph. */
    public synchronized void invalidate() {
        projectedClosedStops = null;
    }

    public synchronized void reproject() {
        var closedStops = closedStopIds();
        dropIfExists();
        neo4j.query("""
                CALL gds.graph.project.cypher(
                  $name,
                  'MATCH (x:StopOnLine)-[:AT_STATION]->(s:Station) WHERE s.status = "OPEN" RETURN id(x) AS id',
                  'MATCH (sa:Station)<-[:AT_STATION]-(a:StopOnLine)-[r:NEXT|TRANSFER_TO]->(b:StopOnLine)-[:AT_STATION]->(sb:Station)
                   WHERE sa.status = "OPEN" AND sb.status = "OPEN"
                   RETURN id(a) AS source, id(b) AS target,
                          coalesce(r.travelTimeSec, r.walkingTimeSec, 180.0) AS fastWeight,
                          CASE type(r) WHEN "TRANSFER_TO" THEN 10000.0 ELSE 1.0 END AS transferWeight'
                ) YIELD graphName, nodeCount, relationshipCount
                RETURN graphName, nodeCount, relationshipCount
                """)
                .bind(GRAPH_NAME).to("name")
                .fetch().one()
                .ifPresent(row -> log.info("Projected GDS graph '{}': {} nodes, {} relationships",
                        row.get("graphName"), row.get("nodeCount"), row.get("relationshipCount")));
        projectedClosedStops = closedStops;
    }

    private void dropIfExists() {
        try {
            neo4j.query("CALL gds.graph.drop($name, false) YIELD graphName RETURN graphName")
                    .bind(GRAPH_NAME).to("name").run();
        } catch (Exception ignored) {
        }
    }
}
