package pl.cinerent.common.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import pl.cinerent.common.config.CineRentProperties;
import pl.cinerent.common.config.SecurityConfig;

class JwtServiceTest {

    private final SecurityConfig config = new SecurityConfig();
    private final CineRentProperties properties = new CineRentProperties(
        new CineRentProperties.Db("CINERENT"),
        new CineRentProperties.Jwt("test-secret-test-secret-test-secret-1234", Duration.ofHours(8)),
        new CineRentProperties.Notifications(false, "noreply@test"));

    @Test
    void tokenCarriesCompanyStoreAndRoles() {
        var key = config.jwtKey(properties);
        JwtService service = new JwtService(config.jwtEncoder(key), properties);
        AppUser user = new AppUser(5, 1L, "Wypożyczalnia Kadr", "EMPLOYEE", AppUser.STORE_MANAGER,
            12L, 3L, "Kadr Centrum", null, "Katarzyna Lis");

        String token = service.issue(user).token();
        Jwt jwt = config.jwtDecoder(key).decode(token);
        AppUser decoded = AppUser.fromJwt(jwt);

        assertThat(decoded).isEqualTo(user);
        assertThat(jwt.getClaimAsStringList("roles")).containsExactly("STORE_MANAGER", "CLERK");
    }

    @Test
    void adminHasAllEmployeeRoles() {
        AppUser admin = new AppUser(1, 1L, "X", "EMPLOYEE", AppUser.COMPANY_ADMIN, 1L, 1L, "S", null, "A");
        assertThat(admin.roles()).containsExactly("COMPANY_ADMIN", "STORE_MANAGER", "CLERK");
    }
}
