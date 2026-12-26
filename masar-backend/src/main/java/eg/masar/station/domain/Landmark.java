package eg.masar.station.domain;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.neo4j.core.schema.Id;
import org.springframework.data.neo4j.core.schema.Node;
import org.springframework.data.neo4j.types.GeographicPoint2d;

/** Loaded by graphrag/load.py. */
@Node("Landmark")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Landmark {
    @Id
    private String landmarkId;
    private String nameEn;
    private String nameAr;
    private String category;
    private GeographicPoint2d location;
}
