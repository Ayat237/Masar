package eg.masar.fare;

import eg.masar.fare.domain.FareTable;
import org.springframework.data.neo4j.repository.Neo4jRepository;

public interface FareRepository extends Neo4jRepository<FareTable, String> {
}
