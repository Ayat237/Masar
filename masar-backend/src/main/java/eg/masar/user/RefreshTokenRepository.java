package eg.masar.user;

import eg.masar.user.domain.RefreshToken;
import org.springframework.data.neo4j.repository.Neo4jRepository;

public interface RefreshTokenRepository extends Neo4jRepository<RefreshToken, String> {
}
