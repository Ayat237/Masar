package eg.masar.line.domain;

import eg.masar.station.domain.Station;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.neo4j.core.schema.Id;
import org.springframework.data.neo4j.core.schema.Node;
import org.springframework.data.neo4j.core.schema.Relationship;

import java.util.ArrayList;
import java.util.List;

@Node("StopOnLine")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StopOnLine {

    @Id
    private String stopOnLineId;

    private Integer sequence;
    private String direction;
    private String platform;
    private String branch;

    @Relationship(type = "AT_STATION", direction = Relationship.Direction.OUTGOING)
    private Station station;

    @Relationship(type = "NEXT", direction = Relationship.Direction.OUTGOING)
    @Builder.Default
    private List<NextRel> nextStops = new ArrayList<>();

    @Relationship(type = "TRANSFER_TO", direction = Relationship.Direction.OUTGOING)
    @Builder.Default
    private List<TransferRel> transfers = new ArrayList<>();
}
