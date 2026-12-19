package pl.cinerent.common.security;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import org.springframework.security.oauth2.jwt.Jwt;

/** Logged-in user as carried in the JWT token. */
public record AppUser(long accountId,
                      Long companyId,
                      String companyName,
                      Role role,
                      Long employeeId,
                      Long storeId,
                      String storeName,
                      Long customerId,
                      String displayName) {

    /** CLERK, STORE_MANAGER, COMPANY_ADMIN are employees; PLATFORM_OPERATOR is the account subtype OPERATOR. */
    public enum Role {
        CLERK, STORE_MANAGER, COMPANY_ADMIN, CUSTOMER, PLATFORM_OPERATOR;

        /** Roles granted with this one: higher employee roles include the lower ones. */
        public List<Role> included() {
            return switch (this) {
                case COMPANY_ADMIN -> List.of(COMPANY_ADMIN, STORE_MANAGER, CLERK);
                case STORE_MANAGER -> List.of(STORE_MANAGER, CLERK);
                case CLERK, CUSTOMER, PLATFORM_OPERATOR -> List.of(this);
            };
        }
    }

    /** Sent to the frontend too, so that it does not repeat the role hierarchy. */
    @JsonProperty
    public List<Role> roles() {
        return role.included();
    }

    public static AppUser fromJwt(Jwt jwt) {
        return new AppUser(
            Long.parseLong(jwt.getSubject()),
            longClaim(jwt, "companyId"),
            jwt.getClaimAsString("companyName"),
            Role.valueOf(jwt.getClaimAsString("role")),
            longClaim(jwt, "employeeId"),
            longClaim(jwt, "storeId"),
            jwt.getClaimAsString("storeName"),
            longClaim(jwt, "customerId"),
            jwt.getClaimAsString("name"));
    }

    private static Long longClaim(Jwt jwt, String name) {
        return switch (jwt.<Object>getClaim(name)) {
            case null -> null;
            case Number n -> n.longValue();
            case Object other -> Long.valueOf(other.toString());
        };
    }
}
