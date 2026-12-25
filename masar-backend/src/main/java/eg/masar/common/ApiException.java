package eg.masar.common;

import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
public class ApiException extends RuntimeException {

    private final ErrorCode code;
    private final HttpStatus status;

    public ApiException(ErrorCode code, HttpStatus status, String message) {
        super(message);
        this.code = code;
        this.status = status;
    }

    public static ApiException notFound(ErrorCode code, String message) {
        return new ApiException(code, HttpStatus.NOT_FOUND, message);
    }

    public static ApiException badRequest(ErrorCode code, String message) {
        return new ApiException(code, HttpStatus.BAD_REQUEST, message);
    }

    public static ApiException conflict(ErrorCode code, String message) {
        return new ApiException(code, HttpStatus.CONFLICT, message);
    }

    public static ApiException unauthorized(ErrorCode code, String message) {
        return new ApiException(code, HttpStatus.UNAUTHORIZED, message);
    }

    public static ApiException tooManyRequests(ErrorCode code, String message) {
        return new ApiException(code, HttpStatus.TOO_MANY_REQUESTS, message);
    }
}
