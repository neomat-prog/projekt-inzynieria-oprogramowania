package pl.cinerent.auth;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;
import pl.cinerent.common.db.PlsqlCalls;

/** Accounts are reached only through PKG_ACCOUNT (the application has no grant on the table). */
@Repository
public class AccountRepository {

    /** Discriminator USER_ACCOUNT.ACCOUNT_TYPE. */
    public enum AccountType { CUSTOMER, EMPLOYEE, OPERATOR }

    public record AccountRow(long accountId, Long companyId, String companyName, AccountType type,
                             String passwordHash, Long customerId, Long employeeId,
                             boolean emailConfirmed, boolean locked, Instant lockedUntil) {
    }

    public record EmployeeRow(long employeeId, long storeId, String storeName, String firstName,
                              String lastName, String role, boolean terminated) {
    }

    private final PlsqlCalls calls;

    public AccountRepository(PlsqlCalls calls) {
        this.calls = calls;
    }

    public List<AccountRow> findForLogin(String login) {
        return calls.cursorFunction("pkg_account.find_for_login", (rs, i) -> new AccountRow(
            rs.getLong("account_id"),
            rs.getObject("company_id", Long.class),
            rs.getString("company_name"),
            AccountType.valueOf(rs.getString("account_type")),
            rs.getString("password_hash"),
            rs.getObject("customer_id", Long.class),
            rs.getObject("employee_id", Long.class),
            rs.getTimestamp("email_confirmed_at") != null,
            "Y".equals(rs.getString("is_locked")),
            toInstant(rs.getTimestamp("locked_until"))), login);
    }

    public Optional<EmployeeRow> employeeDetails(long employeeId) {
        return calls.cursorFunction("pkg_account.employee_details", (rs, i) -> new EmployeeRow(
            rs.getLong("employee_id"),
            rs.getLong("store_id"),
            rs.getString("store_name"),
            rs.getString("first_name"),
            rs.getString("last_name"),
            rs.getString("role"),
            rs.getDate("terminated_on") != null), employeeId).stream().findFirst();
    }

    public void registerLoginAttempt(long accountId, boolean success) {
        calls.procedure("pkg_account.register_login_attempt", accountId, success ? "Y" : "N");
    }

    /** EMPLOYEE is protected by VPD: reading it during login needs the company context. */
    public void confirmEmail(long accountId) {
        calls.procedure("pkg_account.confirm_email", accountId);
    }

    public void setCompanyContext(long companyId) {
        calls.procedure("rental_ctx_pkg.set_company", companyId);
    }

    private static Instant toInstant(Timestamp ts) {
        return ts == null ? null : ts.toInstant();
    }
}
