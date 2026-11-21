package pl.cinerent.common.security;

import java.util.List;
import org.springframework.security.oauth2.jwt.Jwt;

/**
 * Logged-in user as carried in the JWT token.
 *
 * @param role CLERK, STORE_MANAGER, COMPANY_ADMIN (employees), CUSTOMER or PLATFORM_OPERATOR (account subtype OPERATOR)
 */
public record AppUser(long accountId,
                      Long companyId,
                      String companyName,
                      String accountType,
                      String role,
                      Long employeeId,
                      Long storeId,
                      String storeName,
                      Long customerId,
                      String displayName) {

    public static final String CLERK = "CLERK";
    public static final String STORE_MANAGER = "STORE_MANAGER";
    public static final String COMPANY_ADMIN = "COMPANY_ADMIN";
    public static final String CUSTOMER = "CUSTOMER";
    public static final String OPERATOR = "PLATFORM_OPERATOR";

    /** Roles granted to the user; higher employee roles include the lower ones. */
    public List<String> roles() {
        return switch (role) {
            case COMPANY_ADMIN -> List.of(COMPANY_ADMIN, STORE_MANAGER, CLERK);
            case STORE_MANAGER -> List.of(STORE_MANAGER, CLERK);
            default -> List.of(role);
        };
    }

    public static AppUser fromJwt(Jwt jwt) {
        return new AppUser(
            Long.parseLong(jwt.getSubject()),
            longClaim(jwt, "companyId"),
            jwt.getClaimAsString("companyName"),
            jwt.getClaimAsString("accountType"),
            jwt.getClaimAsString("role"),
            longClaim(jwt, "employeeId"),
            longClaim(jwt, "storeId"),
            jwt.getClaimAsString("storeName"),
            longClaim(jwt, "customerId"),
            jwt.getClaimAsString("name"));
    }

    private static Long longClaim(Jwt jwt, String name) {
        Object value = jwt.getClaim(name);
        if (value == null) {
            return null;
        }
        return value instanceof Number n ? n.longValue() : Long.valueOf(value.toString());
    }
}
