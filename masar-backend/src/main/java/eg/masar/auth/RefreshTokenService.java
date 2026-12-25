package eg.masar.auth;

import eg.masar.user.RefreshTokenRepository;
import eg.masar.user.domain.RefreshToken;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.neo4j.core.Neo4jClient;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Map;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class RefreshTokenService {

    private static final int TOKEN_BYTES = 32;
    private final SecureRandom random = new SecureRandom();

    private final RefreshTokenRepository refreshTokens;
    private final Neo4jClient neo4j;

    @Value("${app.jwt.refresh-token-ttl-days:30}")
    private long ttlDays;

    public IssuedToken issue(String userId) {
        var rawBytes = new byte[TOKEN_BYTES];
        random.nextBytes(rawBytes);
        var raw = Base64.getUrlEncoder().withoutPadding().encodeToString(rawBytes);
        var hash = sha256(raw);
        var now = Instant.now();
        var expiry = now.plusSeconds(ttlDays * 24 * 60 * 60);

        neo4j.query("""
                MATCH (u:User {userId: $userId})
                CREATE (t:RefreshToken {hash: $hash, userId: $userId, issuedAt: datetime($now), expiresAt: datetime($exp)})
                CREATE (u)-[:HAS_REFRESH_TOKEN]->(t)
                """)
                .bindAll(Map.of(
                        "userId", userId,
                        "hash", hash,
                        "now", now.toString(),
                        "exp", expiry.toString()))
                .run();

        return new IssuedToken(raw, hash, expiry);
    }

    public Optional<RefreshToken> findValid(String raw) {
        if (raw == null || raw.isBlank()) return Optional.empty();
        var hash = sha256(raw);
        return refreshTokens.findById(hash)
                .filter(t -> t.getExpiresAt() != null && t.getExpiresAt().isAfter(Instant.now()));
    }

    public void revoke(String raw) {
        if (raw == null || raw.isBlank()) return;
        var hash = sha256(raw);
        refreshTokens.deleteById(hash);
    }

    public IssuedToken rotate(String oldRaw, String userId) {
        revoke(oldRaw);
        return issue(userId);
    }

    private static String sha256(String input) {
        try {
            var digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 missing", e);
        }
    }

    public record IssuedToken(String raw, String hash, Instant expiresAt) {}
}
