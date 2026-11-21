package pl.cinerent.common.db;

import java.util.Map;

/** Violation of a business rule; mapped to an HTTP response by GlobalExceptionHandler. */
public class DomainException extends RuntimeException {

    private final ErrorCode code;
    private final Integer oracleCode;
    private final Map<String, Object> data;

    public DomainException(ErrorCode code, String detail) {
        this(code, detail, null, Map.of());
    }

    public DomainException(ErrorCode code, String detail, Integer oracleCode, Map<String, Object> data) {
        super(detail);
        this.code = code;
        this.oracleCode = oracleCode;
        this.data = data == null ? Map.of() : Map.copyOf(data);
    }

    public ErrorCode code() {
        return code;
    }

    public Integer oracleCode() {
        return oracleCode;
    }

    public Map<String, Object> data() {
        return data;
    }
}
