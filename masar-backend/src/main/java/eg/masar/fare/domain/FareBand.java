package eg.masar.fare.domain;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.neo4j.core.schema.GeneratedValue;
import org.springframework.data.neo4j.core.schema.Id;
import org.springframework.data.neo4j.core.schema.Node;

@Node("FareBand")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FareBand {

    @Id
    @GeneratedValue
    private String id;

    private int maxStations;
    private int priceEgp;
}
