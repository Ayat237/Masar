package eg.masar.auth;

import eg.masar.user.domain.User;
import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class JwtServiceTest {

    private static final User USER = User.builder().userId("u1").email("a@example.com").role("USER").build();

    @Test
    void acceptsItsOwnTokens() {
        var jwt = new JwtService("a-test-secret-that-is-longer-than-32-bytes", 15);
        assertEquals("u1", jwt.parse(jwt.generateAccessToken(USER)).getSubject());
    }

    @Test
    void emptySecretMeansADifferentRandomKeyEachTime() {
        var token = new JwtService("", 15).generateAccessToken(USER);
        assertThrows(JwtException.class, () -> new JwtService("", 15).parse(token));
    }

    @Test
    void refusesExampleAndShortSecrets() {
        assertThrows(IllegalStateException.class,
                () -> new JwtService("change-me-in-env-at-least-32-bytes-long-xxxxxxxxxxxxxxxxxxxx", 15));
        assertThrows(IllegalStateException.class, () -> new JwtService("too-short", 15));
    }
}
