package eg.masar.line.domain;

import eg.masar.fare.domain.FareTable;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.neo4j.core.schema.Id;
import org.springframework.data.neo4j.core.schema.Node;
import org.springframework.data.neo4j.core.schema.Relationship;

import java.util.ArrayList;
import java.util.List;

@Node("Line")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Line {

    @Id
    private String lineId;

    private String nameEn;
    private String nameAr;
    private String badge;
    private String color;
    private String mode;
    private String status;
    private Integer headwaySec;

    @Relationship(type = "HAS_STOP", direction = Relationship.Direction.OUTGOING)
    @Builder.Default
    private List<StopOnLine> stops = new ArrayList<>();

    @Relationship(type = "USES_FARE", direction = Relationship.Direction.OUTGOING)
    private FareTable fareTable;
}
