package eg.masar.assistant;

import eg.masar.assistant.dto.AskRequest;
import eg.masar.assistant.dto.AssistantReply;
import eg.masar.auth.AuthPrincipal;
import eg.masar.common.ApiException;
import eg.masar.common.ErrorCode;
import eg.masar.common.RateLimiter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;

@RestController
@RequestMapping("/api/v1/assistant")
@RequiredArgsConstructor
public class AssistantController {

    /** Everyone shares one free Gemini quota, so no visitor may use it all. */
    private final RateLimiter perMinute = new RateLimiter(10, Duration.ofMinutes(1));
    private final RateLimiter perDay = new RateLimiter(100, Duration.ofDays(1));

    private final AssistantService assistant;

    @PostMapping("/ask")
    public AssistantReply ask(@Valid @RequestBody AskRequest request, @AuthenticationPrincipal AuthPrincipal user,
                              HttpServletRequest http) {
        // Not X-Forwarded-For: anyone can write that header and get a fresh limit.
        var visitor = http.getRemoteAddr();
        if (!perMinute.tryAcquire(visitor) || !perDay.tryAcquire(visitor)) {
            throw ApiException.tooManyRequests(ErrorCode.RATE_LIMITED, "Too many questions, try again shortly");
        }
        return assistant.ask(request.question().trim(), request.goingTo(), user == null ? null : user.userId());
    }
}
