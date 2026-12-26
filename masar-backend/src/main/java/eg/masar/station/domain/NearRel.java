package eg.masar.station.domain;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.neo4j.core.schema.RelationshipId;
import org.springframework.data.neo4j.core.schema.RelationshipProperties;
import org.springframework.data.neo4j.core.schema.TargetNode;

@RelationshipProperties
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NearRel {

    @RelationshipId
    private Long id;

    /** Straight line, not a walk. */
    private Integer distanceM;

    /** True on the one station we recommend for the landmark. */
    private Boolean main;

    @TargetNode
    private Landmark landmark;
}
