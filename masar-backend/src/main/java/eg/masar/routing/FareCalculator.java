package eg.masar.routing;

import eg.masar.routing.dto.FareDto;
import eg.masar.routing.dto.FareLegDto;
import eg.masar.routing.dto.RouteLegDto;
import lombok.RequiredArgsConstructor;
import org.springframework.data.neo4j.core.Neo4jClient;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class FareCalculator {

    private static final List<String> MODES = List.of("METRO", "MONORAIL");

    private final Neo4jClient neo4j;

    public FareDto compute(List<RouteLegDto> legs) {
        var fareLegs = new ArrayList<FareLegDto>();
        Integer total = 0;
        boolean anyUnknown = false;

        for (var mode : MODES) {
            int stationsCounted = countStationsForMode(legs, mode);
            if (stationsCounted == 0) continue;
            Integer price = lookupFarePrice(mode, stationsCounted).orElse(null);
            fareLegs.add(new FareLegDto(mode, stationsCounted, price));
            if (price == null) anyUnknown = true;
            else total += price;
        }

        var fareVersion = fareLegs.stream().map(FareLegDto::mode).findFirst()
                .flatMap(this::lookupFareVersion).orElse(null);

        return new FareDto(
                "EGP",
                anyUnknown ? null : (fareLegs.isEmpty() ? null : total),
                fareLegs,
                fareVersion,
                anyUnknown ? "price not available" : "standard single ticket");
    }

    private int countStationsForMode(List<RouteLegDto> legs, String mode) {
        var ids = new LinkedHashSet<String>();
        String last = null;
        int count = 0;
        for (var leg : legs) {
            if (!mode.equals(leg.line().mode())) continue;
            for (var st : leg.stops()) {
                if (last == null || !last.equals(st.id())) {
                    count++;
                    last = st.id();
                }
            }
        }
        return count;
    }

    private Optional<Integer> lookupFarePrice(String mode, int stationCount) {
        var opt = neo4j.query("""
                MATCH (ft:FareTable {mode: $mode})-[:HAS_BAND]->(b:FareBand)
                WHERE b.maxStations >= $count
                RETURN b.priceEgp AS price
                ORDER BY b.maxStations ASC LIMIT 1
                """)
                .bindAll(Map.of("mode", mode, "count", stationCount))
                .fetch().one();
        return opt.map(row -> row.get("price")).filter(v -> v != null)
                .map(v -> ((Number) v).intValue());
    }

    private Optional<String> lookupFareVersion(String mode) {
        var opt = neo4j.query("""
                MATCH (ft:FareTable {mode: $mode}) RETURN ft.version AS version LIMIT 1
                """)
                .bind(mode).to("mode").fetch().one();
        return opt.map(row -> (String) row.get("version")).filter(v -> v != null);
    }
}
