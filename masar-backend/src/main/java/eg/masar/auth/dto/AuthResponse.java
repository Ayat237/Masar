package eg.masar.auth.dto;

public record AuthResponse(
        String accessToken,
        long accessTokenTtlSeconds,
        UserDto user
) {}
