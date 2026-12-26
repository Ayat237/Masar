package eg.masar.auth;

import eg.masar.common.RateLimiter;
import org.springframework.stereotype.Component;

import java.time.Duration;

@Component
public class LoginRateLimiter extends RateLimiter {

    public LoginRateLimiter() {
        super(5, Duration.ofMinutes(1));
    }
}
