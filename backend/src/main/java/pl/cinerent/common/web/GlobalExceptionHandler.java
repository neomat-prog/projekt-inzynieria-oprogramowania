package pl.cinerent.common.web;

import java.time.Instant;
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

    private final OracleErrorTranslator translator;

    public GlobalExceptionHandler(OracleErrorTranslator translator) {
        this.translator = translator;
    }

    @ExceptionHandler(DomainException.class)
    public ResponseEntity<ApiError> domain(DomainException e) {
        return body(e);
    }

    /** Errors of packages and triggers (ORA-200xx) arrive wrapped by Spring JDBC. */
    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<ApiError> database(DataAccessException e) {
        return translator.findSqlException(e)
            .flatMap(translator::toDomainException)
            .map(this::body)
            .orElseGet(() -> {
                log.error("Database error", e);
                return ResponseEntity.status(ErrorCode.DATABASE_ERROR.status())
                    .body(error(ErrorCode.DATABASE_ERROR, null, "Database error", Map.of()));
            });
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> validation(MethodArgumentNotValidException e) {
        Map<String, Object> fields = new LinkedHashMap<>();
        for (FieldError fe : e.getBindingResult().getFieldErrors()) {
            fields.put(fe.getField(), fe.getDefaultMessage());
        }
        return ResponseEntity.badRequest().body(error(ErrorCode.VALIDATION, null, "Invalid request", fields));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiError> unreadable(HttpMessageNotReadableException e) {
        return ResponseEntity.badRequest().body(error(ErrorCode.VALIDATION, null, "Invalid request body", Map.of()));
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiError> forbidden(AccessDeniedException e) {
        return ResponseEntity.status(ErrorCode.FORBIDDEN.status())
            .body(error(ErrorCode.FORBIDDEN, null, "Access denied", Map.of()));
    }

    @ExceptionHandler(AuthenticationCredentialsNotFoundException.class)
    public ResponseEntity<ApiError> unauthenticated(AuthenticationCredentialsNotFoundException e) {
        return ResponseEntity.status(401).body(error(ErrorCode.INVALID_CREDENTIALS, null, e.getMessage(), Map.of()));
    }

    private ResponseEntity<ApiError> body(DomainException e) {
        return ResponseEntity.status(e.code().status())
            .body(error(e.code(), e.oracleCode(), e.getMessage(), e.data()));
    }

    private static ApiError error(ErrorCode code, Integer oracleCode, String detail, Map<String, Object> data) {
        return new ApiError(code.name(), oracleCode, detail, data, Instant.now());
    }
}
