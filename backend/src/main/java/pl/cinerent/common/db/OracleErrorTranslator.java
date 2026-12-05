package pl.cinerent.common.db;

import java.sql.SQLException;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Turns Oracle errors into domain exceptions: ORA-20010 … ORA-20099 raised by the packages
 * and triggers become HTTP 409 with a code the frontend translates into a Polish message.
 */
public final class OracleErrorTranslator {

    private static final Pattern MESSAGE = Pattern.compile("ORA-\\d{5}: ([^\\n]*)");

    private OracleErrorTranslator() {
    }

    /** Domain exception for a known Oracle error anywhere in the causes; empty for technical errors. */
    public static Optional<DomainException> translate(Throwable t) {
        return findSqlException(t).flatMap(OracleErrorTranslator::toDomainException);
    }

    static Optional<DomainException> toDomainException(SQLException e) {
        int code = e.getErrorCode();
        ErrorCode errorCode = switch (code) {
            case 54, 30006 -> ErrorCode.ROW_LOCKED;
            case 1 -> ErrorCode.DUPLICATE;
            case 1400, 2290, 2291, 2292 -> ErrorCode.CONSTRAINT_VIOLATION;
            default -> code >= 20000 && code <= 20999 ? ErrorCode.ofOracleCode(code) : null;
        };
        String detail = errorCode == ErrorCode.ROW_LOCKED
            ? "The record is being changed at another counter"
            : firstMessage(e.getMessage());
        return Optional.ofNullable(errorCode).map(c -> new DomainException(c, detail));
    }

    /** Spring wraps the SQLException in a DataAccessException. */
    static Optional<SQLException> findSqlException(Throwable t) {
        return Stream.iterate(t, Objects::nonNull, Throwable::getCause)
            .filter(SQLException.class::isInstance)
            .map(SQLException.class::cast)
            .findFirst();
    }

    static String firstMessage(String message) {
        if (message == null) {
            return "";
        }
        var m = MESSAGE.matcher(message);
        return m.find() ? m.group(1).trim() : message.trim();
    }
}
