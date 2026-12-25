package eg.masar.common;

import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.TypeMismatchException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.UUID;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ApiError> handleApi(ApiException ex, HttpServletRequest req) {
        return ResponseEntity.status(ex.getStatus())
                .body(new ApiError(ex.getCode().name(), ex.getMessage(), requestId(req)));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> handleValidation(MethodArgumentNotValidException ex, HttpServletRequest req) {
        var first = ex.getBindingResult().getFieldErrors().stream().findFirst();
        var message = first.map(fe -> fe.getField() + ": " + fe.getDefaultMessage()).orElse("Validation failed");
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(new ApiError(ErrorCode.VALIDATION_FAILED.name(), message, requestId(req)));
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, TypeMismatchException.class})
    public ResponseEntity<ApiError> handleUnreadable(Exception ex, HttpServletRequest req) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(new ApiError(ErrorCode.VALIDATION_FAILED.name(), "Request is missing a value or has an invalid one", requestId(req)));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> handleUnknown(Exception ex, HttpServletRequest req) {
        var rid = requestId(req);
        // Spring's own 4xx errors: unknown address, wrong method, missing parameter
        if (ex instanceof ErrorResponse error && error.getStatusCode().is4xxClientError()) {
            var code = error.getStatusCode().value() == 404 ? ErrorCode.NOT_FOUND : ErrorCode.VALIDATION_FAILED;
            return ResponseEntity.status(error.getStatusCode()).body(new ApiError(code.name(), ex.getMessage(), rid));
        }
        log.error("Unhandled exception (requestId={})", rid, ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new ApiError(ErrorCode.INTERNAL_ERROR.name(), "Unexpected server error", rid));
    }

    private static String requestId(HttpServletRequest req) {
        var header = req.getHeader("X-Request-Id");
        return (header != null && !header.isBlank()) ? header : UUID.randomUUID().toString();
    }
}
