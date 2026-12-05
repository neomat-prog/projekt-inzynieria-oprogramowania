package pl.cinerent.common.web;

import java.util.LinkedHashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import pl.cinerent.common.db.DomainException;
import pl.cinerent.common.db.ErrorCode;
import pl.cinerent.common.db.OracleErrorTranslator;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(DomainException.class)
    public ResponseEntity<ApiError> domain(DomainException e) {
        return error(e.code(), e.getMessage(), e.data());
    }

    /** Errors of packages and triggers (ORA-200xx) arrive wrapped by Spring JDBC. */
    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<ApiError> database(DataAccessException e) {
        return OracleErrorTranslator.translate(e)
            .map(this::domain)
            .orElseGet(() -> {
                log.error("Database error", e);
                return error(ErrorCode.DATABASE_ERROR, "Database error", Map.of());
            });
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> validation(MethodArgumentNotValidException e) {
        Map<String, Object> fields = new LinkedHashMap<>();
        for (FieldError fe : e.getBindingResult().getFieldErrors()) {
            fields.put(fe.getField(), fe.getDefaultMessage());
        }
        return error(ErrorCode.VALIDATION, "Invalid request", fields);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiError> unreadable(HttpMessageNotReadableException e) {
        return error(ErrorCode.VALIDATION, "Invalid request body", Map.of());
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiError> forbidden(AccessDeniedException e) {
        return error(ErrorCode.FORBIDDEN, "Access denied", Map.of());
    }

    @ExceptionHandler(AuthenticationCredentialsNotFoundException.class)
    public ResponseEntity<ApiError> unauthenticated(AuthenticationCredentialsNotFoundException e) {
        return error(ErrorCode.INVALID_CREDENTIALS, e.getMessage(), Map.of());
    }

    private static ResponseEntity<ApiError> error(ErrorCode code, String detail, Map<String, Object> data) {
        return ResponseEntity.status(code.status()).body(new ApiError(code.name(), detail, data));
    }
}
