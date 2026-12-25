package eg.masar.auth.dto;

import eg.masar.user.domain.User;

public record UserDto(
        String userId,
        String name,
        String email,
        String role,
        String language
) {
    public static UserDto from(User u) {
        return new UserDto(u.getUserId(), u.getName(), u.getEmail(), u.getRole(), u.getLanguage());
    }
}
