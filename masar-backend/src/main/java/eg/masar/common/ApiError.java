package eg.masar.common;

public record ApiError(String code, String message, String requestId) {
}
