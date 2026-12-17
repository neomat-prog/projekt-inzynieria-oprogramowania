package pl.cinerent.common.db;

import java.util.function.Supplier;

/**
 * Company for work that does not come from an HTTP request, e.g. a Kafka listener. The VPD
 * context is set when a connection is taken from the pool, so the transaction has to start
 * inside {@link #runAs}.
 */
public final class CompanyContext {

    private static final ThreadLocal<Long> COMPANY = new ThreadLocal<>();

    private CompanyContext() {
    }

    public static void runAs(long companyId, Runnable action) {
        callAs(companyId, () -> {
            action.run();
            return null;
        });
    }

    public static <T> T callAs(long companyId, Supplier<T> action) {
        Long previous = COMPANY.get();
        COMPANY.set(companyId);
        try {
            return action.get();
        } finally {
            if (previous == null) {
                COMPANY.remove();
            } else {
                COMPANY.set(previous);
            }
        }
    }

    /** Company set by {@link #runAs}; null outside of it. */
    public static Long current() {
        return COMPANY.get();
    }
}
