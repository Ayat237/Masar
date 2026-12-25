package eg.masar.routing;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.data.neo4j.core.Neo4jClient;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@Order(3)
@RequiredArgsConstructor
public class GraphProjectionService implements CommandLineRunner {

    public static final String GRAPH_NAME = "masar_transit";
    public static final String WEIGHT_FAST = "fastWeight";
    public static final String WEIGHT_TRANSFER = "transferWeight";

    private final Neo4jClient neo4j;

    @Override
    public void run(String... args) {
        try {
            reproject();
        } catch (Exception e) {
            log.warn("GDS graph projection failed — FASTEST and FEWEST_TRANSFERS will fall back to Cypher. Reason: {}",
                    e.getMessage());
        }
    }

    public void reproject() {
        dropIfExists();
        neo4j.query("""
                CALL gds.graph.project.cypher(
                  $name,
                  'MATCH (x:StopOnLine) RETURN id(x) AS id',
                  'MATCH (a:StopOnLine)-[r:NEXT|TRANSFER_TO]->(b:StopOnLine)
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
    }

    private void dropIfExists() {
        try {
            neo4j.query("CALL gds.graph.drop($name, false) YIELD graphName RETURN graphName")
                    .bind(GRAPH_NAME).to("name").run();
        } catch (Exception ignored) {
        }
    }
}
