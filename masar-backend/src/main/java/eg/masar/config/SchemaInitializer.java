package eg.masar.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.ResourceLoader;
import org.springframework.data.neo4j.core.Neo4jClient;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

@Slf4j
@Component
@Order(1)
@RequiredArgsConstructor
public class SchemaInitializer implements CommandLineRunner {

    private static final Pattern STATEMENT_SEPARATOR = Pattern.compile(";\\s*(?:\\r?\\n|$)");
    private final Neo4jClient neo4jClient;
    private final ResourceLoader resourceLoader;

    @Override
    public void run(String... args) throws Exception {
        var resource = resourceLoader.getResource("classpath:cypher/01-constraints.cypher");
        var script = resource.getContentAsString(StandardCharsets.UTF_8);
        var statements = STATEMENT_SEPARATOR.split(script);
        int applied = 0;
        for (var raw : statements) {
            var stmt = raw.trim();
            if (stmt.isEmpty() || stmt.startsWith("//")) continue;
            neo4jClient.query(stmt).run();
            applied++;
        }
        log.info("Applied {} schema statements from 01-constraints.cypher", applied);
    }
}
