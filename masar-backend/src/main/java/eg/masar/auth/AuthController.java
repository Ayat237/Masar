package eg.masar.auth;

import eg.masar.auth.dto.AuthResponse;
import eg.masar.auth.dto.LoginRequest;
import eg.masar.auth.dto.RegisterRequest;
import eg.masar.common.ApiException;
import eg.masar.common.ErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final CookieService cookieService;

    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest req,
                                                 HttpServletResponse response) {
        var result = authService.register(req);
        cookieService.writeRefreshCookie(response, result.refreshRaw());
        return ResponseEntity.ok(result.body());
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest req,
                                              HttpServletRequest httpRequest,
                                              HttpServletResponse response) {
        var ip = clientIp(httpRequest);
        var result = authService.login(req, ip);
        cookieService.writeRefreshCookie(response, result.refreshRaw());
        return ResponseEntity.ok(result.body());
    }

    @PostMapping("/refresh")
    public ResponseEntity<AuthResponse> refresh(HttpServletRequest request, HttpServletResponse response) {
        var raw = cookieService.readRefreshCookie(request)
                .orElseThrow(() -> ApiException.unauthorized(ErrorCode.INVALID_TOKEN, "Missing refresh cookie"));
        var result = authService.refresh(raw);
        cookieService.writeRefreshCookie(response, result.refreshRaw());
        return ResponseEntity.ok(result.body());
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(HttpServletRequest request, HttpServletResponse response) {
        cookieService.readRefreshCookie(request).ifPresent(authService::logout);
        cookieService.clearRefreshCookie(response);
        return ResponseEntity.noContent().build();
    }

    private static String clientIp(HttpServletRequest req) {
        var fwd = req.getHeader("X-Forwarded-For");
        if (fwd != null && !fwd.isBlank()) return fwd.split(",")[0].trim();
        return req.getRemoteAddr();
    }
}
