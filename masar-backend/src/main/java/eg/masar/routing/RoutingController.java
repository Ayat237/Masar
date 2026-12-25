package eg.masar.routing;

import eg.masar.auth.AuthPrincipal;
import eg.masar.routing.dto.RoutePlanRequest;
import eg.masar.routing.dto.RoutePlanResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/routes")
@RequiredArgsConstructor
public class RoutingController {

    private final RoutingService routingService;

    @PostMapping("/plan")
    public RoutePlanResponse plan(@Valid @RequestBody RoutePlanRequest request) {
        return routingService.plan(request, currentUserId());
    }

    private static String currentUserId() {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof AuthPrincipal p) return p.userId();
        return null;
    }
}
