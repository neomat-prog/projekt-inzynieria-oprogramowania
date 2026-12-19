package pl.cinerent.testsupport;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.Callable;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import pl.cinerent.common.config.SecurityConfig;
import pl.cinerent.common.db.CompanyContext;
import pl.cinerent.common.db.PlsqlCalls;
import pl.cinerent.common.security.AppUser.Role;

/**
 * Logs in a demo user of 09_demo_data.sql the way auth-service does, but without HTTP: the
 * account comes from PKG_ACCOUNT and the token is put straight into the security context.
 */
public class DemoUsers {

    private final PlsqlCalls calls;

    public DemoUsers(PlsqlCalls calls) {
        this.calls = calls;
    }

    /**
     * Inside a test transaction the connection is already taken, so the company context is also
     * set on it here, as auth-service does during a real login.
     */
    public void login(String email) {
        JwtAuthenticationToken token = authentication(email);
        SecurityContextHolder.getContext().setAuthentication(token);
        Object companyId = token.getToken().getClaims().get("companyId");
        if (companyId != null) {
            calls.procedure("rental_ctx_pkg.set_company", companyId);
        }
    }

    /** Runs the action as the given user and restores the previous user afterwards. */
    public <T> T as(String email, Callable<T> action) throws Exception {
        Authentication previous = SecurityContextHolder.getContext().getAuthentication();
        try {
            login(email);
            return action.call();
        } finally {
            SecurityContextHolder.getContext().setAuthentication(previous);
        }
    }

    public JwtAuthenticationToken authentication(String email) {
        Map<String, Object> account = calls.cursorFunction("pkg_account.find_for_login", (rs, i) -> {
            Map<String, Object> row = new HashMap<>();
            row.put("accountId", rs.getLong("account_id"));
            row.put("companyId", rs.getObject("company_id", Long.class));
            row.put("type", rs.getString("account_type"));
            row.put("employeeId", rs.getObject("employee_id", Long.class));
            row.put("customerId", rs.getObject("customer_id", Long.class));
            return row;
        }, email).getFirst();

        Map<String, Object> claims = new HashMap<>();
        claims.put("typ", SecurityConfig.ACCESS);
        claims.put("companyId", account.get("companyId"));
        Role role = switch ((String) account.get("type")) {
            case "OPERATOR" -> Role.PLATFORM_OPERATOR;
            case "CUSTOMER" -> {
                claims.put("customerId", account.get("customerId"));
                yield Role.CUSTOMER;
            }
            default -> employee((Long) account.get("companyId"), (Long) account.get("employeeId"), claims);
        };
        claims.put("role", role.name());
        claims.put("roles", role.included().stream().map(Role::name).toList());
        claims.put("name", email);
        claims.values().removeIf(Objects::isNull);

        Jwt jwt = Jwt.withTokenValue("test")
            .header("alg", "HS256")
            .subject(account.get("accountId").toString())
            .claims(c -> c.putAll(claims))
            .issuedAt(Instant.now())
            .expiresAt(Instant.now().plusSeconds(600))
            .build();
        return new JwtAuthenticationToken(jwt, role.included().stream()
            .map(r -> new SimpleGrantedAuthority("ROLE_" + r.name())).toList());
    }

    /** EMPLOYEE is protected by VPD, so the company is set before reading it. */
    private Role employee(long companyId, long employeeId, Map<String, Object> claims) {
        return CompanyContext.callAs(companyId, () -> {
            calls.procedure("rental_ctx_pkg.set_company", companyId);
            return calls.cursorFunction("pkg_account.employee_details", (rs, i) -> {
                claims.put("employeeId", rs.getLong("employee_id"));
                claims.put("storeId", rs.getLong("store_id"));
                claims.put("storeName", rs.getString("store_name"));
                return Role.valueOf(rs.getString("role"));
            }, employeeId).getFirst();
        });
    }
}
