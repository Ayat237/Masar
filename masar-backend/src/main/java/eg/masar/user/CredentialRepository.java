package eg.masar.user;

import eg.masar.user.domain.Credential;
import org.springframework.data.neo4j.repository.Neo4jRepository;

/**
 * Package-private intent: do not expose Credential to analytics code.
 * Only {@code AuthService} and related classes should depend on it.
 */
public interface CredentialRepository extends Neo4jRepository<Credential, String> {
}
