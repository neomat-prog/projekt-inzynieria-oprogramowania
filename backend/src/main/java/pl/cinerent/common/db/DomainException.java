package pl.cinerent.common.db;

import java.util.Map;

/** Violation of a business rule; mapped to an HTTP response by GlobalExceptionHandler. */
public class DomainException extends RuntimeException {

    private final ErrorCode code;
    private final Map<String, Object> data;

    public DomainException(ErrorCode code, String detail) {
        this(code, detail, Map.of());
    }

    /** @param data details for the frontend, e.g. the companies to choose from */
    public DomainException(ErrorCode code, String detail, Map<String, Object> data) {
        super(detail);
        this.code = code;
        this.data = Map.copyOf(data);
    }

    public ErrorCode code() {
        return code;
    }

    public Map<String, Object> data() {
        return data;
    }
}
