package eg.masar.station;

import eg.masar.station.domain.Station;
import org.springframework.data.neo4j.repository.Neo4jRepository;

public interface StationRepository extends Neo4jRepository<Station, String> {
}
