package eg.masar.line;

import eg.masar.line.domain.Line;
import org.springframework.data.neo4j.repository.Neo4jRepository;

public interface LineRepository extends Neo4jRepository<Line, String> {
}
