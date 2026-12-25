package eg.masar.auth;

import eg.masar.auth.dto.AuthResponse;
import eg.masar.auth.dto.LoginRequest;
import eg.masar.auth.dto.RegisterRequest;
import eg.masar.auth.dto.UserDto;
import eg.masar.common.ApiException;
import eg.masar.common.ErrorCode;
import eg.masar.user.CredentialRepository;
import eg.masar.user.UserRepository;
import eg.masar.user.domain.Credential;
import eg.masar.user.domain.User;
import lombok.RequiredArgsConstructor;
import org.springframework.data.neo4j.core.Neo4jClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository users;
    private final CredentialRepository credentials;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwt;
    private final RefreshTokenService refreshTokens;
    private final LoginRateLimiter rateLimiter;
    private final Neo4jClient neo4j;

    @Transactional
    public RegistrationResult register(RegisterRequest req) {
        var email = req.email().trim().toLowerCase();
        if (users.existsByEmail(email)) {
            throw ApiException.conflict(ErrorCode.EMAIL_ALREADY_EXISTS, "Email already registered");
        }

        var hash = passwordEncoder.encode(req.password());
        var credential = credentials.save(Credential.builder()
                .passwordHash(hash)
                .build());

        var user = User.builder()
                .userId(UUID.randomUUID().toString())
                .name(req.name().trim())
                .email(email)
                .role("USER")
                .language(req.language() == null || req.language().isBlank() ? "en" : req.language())
                .createdAt(Instant.now())
                .build();
        users.save(user);

        neo4j.query("""
                MATCH (u:User {userId: $uid})
                MATCH (c:Credential) WHERE elementId(c) = $credElementId OR c.id = $credId
                MERGE (u)-[:HAS_CREDENTIAL]->(c)
                """)
                .bindAll(Map.of(
                        "uid", user.getUserId(),
                        "credElementId", "",
                        "credId", credential.getId()))
                .run();

        var refresh = refreshTokens.issue(user.getUserId());
        var access = jwt.generateAccessToken(user);
        return new RegistrationResult(
                new AuthResponse(access, jwt.accessTokenTtlSeconds(), UserDto.from(user)),
                refresh.raw());
    }

    public LoginResult login(LoginRequest req, String ip) {
        if (!rateLimiter.tryAcquire(ip)) {
            throw ApiException.tooManyRequests(ErrorCode.RATE_LIMITED, "Too many login attempts, try again shortly");
        }

        var email = req.email().trim().toLowerCase();
        var userOpt = users.findByEmail(email);
        var hash = userOpt.map(u -> loadCredentialHash(u.getUserId())).orElse(Optional.empty());

        if (userOpt.isEmpty() || hash.isEmpty() || !passwordEncoder.matches(req.password(), hash.get())) {
            throw ApiException.unauthorized(ErrorCode.INVALID_CREDENTIALS, "Invalid email or password");
        }
        var user = userOpt.get();
        markLoggedIn(user.getUserId());

        var refresh = refreshTokens.issue(user.getUserId());
        var access = jwt.generateAccessToken(user);
        return new LoginResult(
                new AuthResponse(access, jwt.accessTokenTtlSeconds(), UserDto.from(user)),
                refresh.raw());
    }

    public RefreshResult refresh(String rawRefreshToken) {
        var token = refreshTokens.findValid(rawRefreshToken)
                .orElseThrow(() -> ApiException.unauthorized(ErrorCode.INVALID_TOKEN, "Invalid or expired refresh token"));
        var user = users.findById(token.getUserId())
                .orElseThrow(() -> ApiException.unauthorized(ErrorCode.INVALID_TOKEN, "User no longer exists"));
        var rotated = refreshTokens.rotate(rawRefreshToken, user.getUserId());
        var access = jwt.generateAccessToken(user);
        return new RefreshResult(
                new AuthResponse(access, jwt.accessTokenTtlSeconds(), UserDto.from(user)),
                rotated.raw());
    }

    public void logout(String rawRefreshToken) {
        refreshTokens.revoke(rawRefreshToken);
    }

    private Optional<String> loadCredentialHash(String userId) {
        return neo4j.query("""
                MATCH (:User {userId: $uid})-[:HAS_CREDENTIAL]->(c:Credential)
                RETURN c.passwordHash AS hash LIMIT 1
                """)
                .bind(userId).to("uid")
                .fetch().one()
                .map(row -> (String) row.get("hash"))
                .filter(h -> h != null);
    }

    private void markLoggedIn(String userId) {
        neo4j.query("""
                MATCH (:User {userId: $uid})-[:HAS_CREDENTIAL]->(c:Credential)
                SET c.lastLoginAt = datetime()
                """).bind(userId).to("uid").run();
    }

    public record RegistrationResult(AuthResponse body, String refreshRaw) {}
    public record LoginResult(AuthResponse body, String refreshRaw) {}
    public record RefreshResult(AuthResponse body, String refreshRaw) {}
}
