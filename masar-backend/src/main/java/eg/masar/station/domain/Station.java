package eg.masar.station.domain;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.neo4j.core.schema.Id;
import org.springframework.data.neo4j.core.schema.Node;
import org.springframework.data.neo4j.core.schema.Relationship;
import org.springframework.data.neo4j.types.GeographicPoint2d;

import java.util.ArrayList;
import java.util.List;

@Node("Station")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Station {

    @Id
    private String stationId;

    private String nameEn;
    private String nameAr;
    private GeographicPoint2d location;
    private String type;
    private String status;

    @Relationship(type = "NEAR", direction = Relationship.Direction.OUTGOING)
    @Builder.Default
    private List<NearRel> landmarks = new ArrayList<>();

    @Relationship(type = "SOURCED_FROM", direction = Relationship.Direction.OUTGOING)
    private DataSource source;
}
