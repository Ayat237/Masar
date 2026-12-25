package eg.masar.user.domain;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.neo4j.core.schema.Id;
import org.springframework.data.neo4j.core.schema.Node;
import org.springframework.data.neo4j.core.schema.Relationship;

import java.time.Instant;

@Node("User")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class User {

    @Id
    private String userId;

    private String name;
    private String email;
    private String role;
    private String language;
    private Instant createdAt;

    @Relationship(type = "HAS_CREDENTIAL", direction = Relationship.Direction.OUTGOING)
    private Credential credential;
}
