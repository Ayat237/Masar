package eg.masar.auth;

public record AuthPrincipal(String userId, String email, String role) {
    public String authority() {
        return "ROLE_" + (role == null ? "USER" : role.toUpperCase());
    }
}
