package eg.masar.fare.domain;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.neo4j.core.schema.GeneratedValue;
import org.springframework.data.neo4j.core.schema.Id;
import org.springframework.data.neo4j.core.schema.Node;
import org.springframework.data.neo4j.core.schema.Relationship;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Node("FareTable")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FareTable {

    @Id
    @GeneratedValue
    private String id;

    private String mode;
    private String currency;
    private LocalDate effectiveFrom;
    private String version;

    @Relationship(type = "HAS_BAND", direction = Relationship.Direction.OUTGOING)
    @Builder.Default
    private List<FareBand> bands = new ArrayList<>();
}
