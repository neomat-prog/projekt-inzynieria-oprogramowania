package pl.cinerent.common.db;

import java.util.Arrays;
import java.util.Optional;
import org.springframework.http.HttpStatus;

/**
 * Error codes returned to the frontend. Codes of business rules come from the database
 * (RAISE_APPLICATION_ERROR -20010 … -20099); the frontend shows them as Polish messages.
 */
public enum ErrorCode {
    NOT_AVAILABLE(20010, HttpStatus.CONFLICT),
    LIMIT_EXCEEDED(20011, HttpStatus.CONFLICT),
    UNPAID_BALANCE(20012, HttpStatus.CONFLICT),
    AGE_RATING(20013, HttpStatus.CONFLICT),
    RESERVED_FOR_OTHER(20014, HttpStatus.CONFLICT),
    CUSTOMER_BLOCKED(20015, HttpStatus.CONFLICT),
    NOT_FOUND(20016, HttpStatus.NOT_FOUND),
    NOT_RENTED(20017, HttpStatus.CONFLICT),
    NO_PRICE(20018, HttpStatus.CONFLICT),
    CANNOT_EXTEND(20019, HttpStatus.CONFLICT),
    INVALID_STATE(20020, HttpStatus.CONFLICT),
    TOO_YOUNG(20021, HttpStatus.CONFLICT),
    CANNOT_ANONYMIZE(20022, HttpStatus.CONFLICT),
    INVALID_RETURN_TIME(20023, HttpStatus.CONFLICT),
    CONSENT_IMMUTABLE(20024, HttpStatus.CONFLICT),
    GENRE_CYCLE(20025, HttpStatus.CONFLICT),
    MANAGER_OTHER_COMPANY(20026, HttpStatus.CONFLICT),
    /** any other ORA-20xxx raised by a package or trigger */
    BUSINESS_RULE(0, HttpStatus.CONFLICT),

    ROW_LOCKED(0, HttpStatus.CONFLICT),
    DUPLICATE(0, HttpStatus.CONFLICT),
    CONSTRAINT_VIOLATION(0, HttpStatus.UNPROCESSABLE_ENTITY),
    VALIDATION(0, HttpStatus.BAD_REQUEST),
    INVALID_CREDENTIALS(0, HttpStatus.UNAUTHORIZED),
    ACCOUNT_LOCKED(0, HttpStatus.LOCKED),
    ACCOUNT_NOT_CONFIRMED(0, HttpStatus.FORBIDDEN),
    ACCOUNT_DISABLED(0, HttpStatus.FORBIDDEN),
    AMBIGUOUS_LOGIN(0, HttpStatus.CONFLICT),
    FORBIDDEN(0, HttpStatus.FORBIDDEN),
    DATABASE_ERROR(0, HttpStatus.INTERNAL_SERVER_ERROR);

    private final int oracleCode;
    private final HttpStatus status;

    ErrorCode(int oracleCode, HttpStatus status) {
        this.oracleCode = oracleCode;
        this.status = status;
    }

    public int oracleCode() {
        return oracleCode;
    }

    public HttpStatus status() {
        return status;
    }

    public static Optional<ErrorCode> ofOracleCode(int code) {
        return Arrays.stream(values()).filter(e -> e.oracleCode != 0 && e.oracleCode == code).findFirst();
    }
}
