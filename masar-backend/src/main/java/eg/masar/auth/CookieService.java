package eg.masar.auth;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class CookieService {

    public static final String REFRESH_COOKIE = "masar_refresh";
    private static final String COOKIE_PATH = "/api/v1/auth";

    private final boolean secureCookies;
    private final long refreshTokenTtlDays;

    public CookieService(@Value("${app.jwt.refresh-token-ttl-days:30}") long refreshTokenTtlDays,
                         @Value("${app.cookies.secure:false}") boolean secureCookies) {
        this.refreshTokenTtlDays = refreshTokenTtlDays;
        this.secureCookies = secureCookies;
    }

    public void writeRefreshCookie(HttpServletResponse response, String rawToken) {
        var cookie = new Cookie(REFRESH_COOKIE, rawToken);
        cookie.setHttpOnly(true);
        cookie.setSecure(secureCookies);
        cookie.setPath(COOKIE_PATH);
        cookie.setMaxAge((int) (refreshTokenTtlDays * 24 * 60 * 60));
        cookie.setAttribute("SameSite", "Lax");
        response.addCookie(cookie);
    }

    public void clearRefreshCookie(HttpServletResponse response) {
        var cookie = new Cookie(REFRESH_COOKIE, "");
        cookie.setHttpOnly(true);
        cookie.setSecure(secureCookies);
        cookie.setPath(COOKIE_PATH);
        cookie.setMaxAge(0);
        cookie.setAttribute("SameSite", "Lax");
        response.addCookie(cookie);
    }

    public Optional<String> readRefreshCookie(HttpServletRequest request) {
        if (request.getCookies() == null) return Optional.empty();
        for (var c : request.getCookies()) {
            if (REFRESH_COOKIE.equals(c.getName()) && c.getValue() != null && !c.getValue().isBlank()) {
                return Optional.of(c.getValue());
            }
        }
        return Optional.empty();
    }
}
