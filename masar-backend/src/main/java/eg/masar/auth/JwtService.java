package eg.masar.auth;

import eg.masar.user.domain.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Date;

@Slf4j
@Component
public class JwtService {

    private final SecretKey key;
    private final long accessTokenTtlSeconds;

    public JwtService(@Value("${app.jwt.secret:}") String secret,
                      @Value("${app.jwt.access-token-ttl-minutes:15}") long accessTokenTtlMinutes) {
        this.key = Keys.hmacShaKeyFor(signingKey(secret));
        this.accessTokenTtlSeconds = accessTokenTtlMinutes * 60;
    }

    private static byte[] signingKey(String secret) {
        if (secret.isBlank()) {
            log.warn("JWT_SECRET is not set. Using a random key, so access tokens stop working after a restart.");
            var random = new byte[32];
            new SecureRandom().nextBytes(random);
            return random;
        }
        if (secret.startsWith("change-me")) {
            throw new IllegalStateException("JWT_SECRET is still an example value. Set your own, or leave it empty for local development.");
        }
        var bytes = secret.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32) {
            throw new IllegalStateException("JWT_SECRET must be at least 32 bytes");
        }
        return bytes;
    }

    public String generateAccessToken(User user) {
        var now = Instant.now();
        return Jwts.builder()
                .subject(user.getUserId())
                .claim("email", user.getEmail())
                .claim("role", user.getRole())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(accessTokenTtlSeconds)))
                .signWith(key, Jwts.SIG.HS256)
                .compact();
    }

    public Claims parse(String token) {
        return Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public long accessTokenTtlSeconds() {
        return accessTokenTtlSeconds;
    }
}
