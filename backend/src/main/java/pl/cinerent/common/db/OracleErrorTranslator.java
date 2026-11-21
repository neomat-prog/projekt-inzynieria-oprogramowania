package pl.cinerent.common.db;

import java.sql.SQLException;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * Turns Oracle errors into domain exceptions: ORA-20010 … ORA-20099 raised by the packages
 * and triggers become HTTP 409 with a code the frontend translates into a Polish message.
 */
@Component
public class OracleErrorTranslator {

    private static final Pattern MESSAGE = Pattern.compile("ORA-\\d{5}: ([^\\n]*)");

    /** Domain exception for a known Oracle error, empty for technical errors. */
    public Optional<DomainException> toDomainException(SQLException e) {
        int code = e.getErrorCode();
        String detail = firstMessage(e.getMessage());
        if (code >= 20000 && code <= 20999) {
            ErrorCode ec = ErrorCode.ofOracleCode(code).orElse(ErrorCode.BUSINESS_RULE);
            return Optional.of(new DomainException(ec, detail, code, null));
        }
        return switch (code) {
            case 54, 30006 -> Optional.of(new DomainException(ErrorCode.ROW_LOCKED,
                "The record is being changed at another counter", code, null));
            case 1 -> Optional.of(new DomainException(ErrorCode.DUPLICATE, detail, code, null));
            case 1400, 2290, 2291, 2292 -> Optional.of(
                new DomainException(ErrorCode.CONSTRAINT_VIOLATION, detail, code, null));
            default -> Optional.empty();
        };
    }

    /** Finds the SQLException in a chain of causes (Spring wraps it in DataAccessException). */
    public Optional<SQLException> findSqlException(Throwable t) {
        Throwable current = t;
        while (current != null) {
            if (current instanceof SQLException sql) {
                return Optional.of(sql);
            }
            current = current.getCause();
        }
        return Optional.empty();
    }

    static String firstMessage(String message) {
        if (message == null) {
            return "";
        }
        Matcher m = MESSAGE.matcher(message);
        return m.find() ? m.group(1).trim() : message.trim();
    }
}
