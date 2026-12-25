package eg.masar.me;

import eg.masar.auth.AuthPrincipal;
import eg.masar.common.ApiException;
import eg.masar.common.ErrorCode;
import eg.masar.me.dto.FavoriteRequest;
import eg.masar.me.dto.RecentSearchDto;
import eg.masar.me.dto.SavedRouteDto;
import eg.masar.me.dto.SavedRouteRequest;
import eg.masar.station.dto.StationDto;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/me")
@RequiredArgsConstructor
public class MeController {

    private final MeService meService;

    @GetMapping("/favorites")
    public List<StationDto> listFavorites() {
        return meService.listFavorites(currentUserId());
    }

    @PostMapping("/favorites")
    public ResponseEntity<Void> addFavorite(@Valid @RequestBody FavoriteRequest req) {
        meService.addFavorite(currentUserId(), req.stationId());
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/favorites/{stationId}")
    public ResponseEntity<Void> removeFavorite(@PathVariable String stationId) {
        meService.removeFavorite(currentUserId(), stationId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/routes")
    public List<SavedRouteDto> listSavedRoutes() {
        return meService.listSavedRoutes(currentUserId());
    }

    @PostMapping("/routes")
    public ResponseEntity<Void> saveRoute(@Valid @RequestBody SavedRouteRequest req) {
        meService.saveRoute(currentUserId(), req.routeId(), req.name());
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/routes/{routeId}")
    public ResponseEntity<Void> removeSavedRoute(@PathVariable String routeId) {
        meService.removeSavedRoute(currentUserId(), routeId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/searches")
    public List<RecentSearchDto> listRecentSearches() {
        return meService.listRecentSearches(currentUserId());
    }

    private String currentUserId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof AuthPrincipal p)) {
            throw ApiException.unauthorized(ErrorCode.UNAUTHORIZED, "Authentication required");
        }
        return p.userId();
    }
}
