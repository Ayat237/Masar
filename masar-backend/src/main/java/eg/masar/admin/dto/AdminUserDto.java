package eg.masar.admin.dto;

import java.time.Instant;

public record AdminUserDto(
        String userId,
        String name,
        String email,
        String role,
        String language,
        Instant createdAt,
        Instant lastLoginAt,
        long searchCount,
        long favoriteCount,
        long savedRouteCount
) {}
