package pl.cinerent.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import javax.crypto.SecretKey;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtException;
import pl.cinerent.common.config.CineRentProperties;
import pl.cinerent.common.config.SecurityConfig;
import pl.cinerent.common.db.DomainException;
import pl.cinerent.common.security.AppUser.Role;
import pl.cinerent.common.security.AppUser;

class JwtServiceTest {

    private final SecurityConfig config = new SecurityConfig();
    private final CineRentProperties properties = new CineRentProperties(
        new CineRentProperties.Jwt("test-secret-test-secret-test-secret-1234", Duration.ofMinutes(15), Duration.ofHours(8)),
        new CineRentProperties.Notifications("noreply@test"));
    private final SecretKey key = config.jwtKey(properties);
    private final JwtService service = new JwtService(config.jwtEncoder(key), key, properties);
    private final AppUser user = new AppUser(5, 1L, "Wypożyczalnia Kadr", Role.STORE_MANAGER,
        12L, 3L, "Kadr Centrum", null, "Katarzyna Lis");

    @Test
    void tokenCarriesCompanyStoreAndRoles() {
        String token = service.issue(user).token();
        Jwt jwt = config.jwtDecoder(key).decode(token);
        AppUser decoded = AppUser.fromJwt(jwt);

        assertThat(decoded).isEqualTo(user);
        assertThat(jwt.getClaimAsStringList("roles")).containsExactly("STORE_MANAGER", "CLERK");
    }

    @Test
    void accessTokenLastsFifteenMinutes() {
        Jwt jwt = config.jwtDecoder(key).decode(service.issue(user).token());
        assertThat(Duration.between(jwt.getIssuedAt(), jwt.getExpiresAt())).isEqualTo(Duration.ofMinutes(15));
    }

    @Test
    void refreshTokenIssuesNewAccessTokenForSameUser() {
        LoginResponse login = service.issue(user);

        LoginResponse refreshed = service.refresh(login.refreshToken());

        assertThat(AppUser.fromJwt(config.jwtDecoder(key).decode(refreshed.token()))).isEqualTo(user);
        assertThat(refreshed.user()).isEqualTo(user);
        assertThat(refreshed.refreshToken()).isEqualTo(login.refreshToken());
    }

    @Test
    void refreshTokenIsNotAnAccessToken() {
        String refreshToken = service.issue(user).refreshToken();
        assertThatThrownBy(() -> config.jwtDecoder(key).decode(refreshToken)).isInstanceOf(JwtException.class);
    }

    @Test
    void accessTokenCannotRefresh() {
        String accessToken = service.issue(user).token();
        assertThatThrownBy(() -> service.refresh(accessToken)).isInstanceOf(DomainException.class);
    }

    @Test
    void adminHasAllEmployeeRoles() {
        AppUser admin = new AppUser(1, 1L, "X", Role.COMPANY_ADMIN, 1L, 1L, "S", null, "A");
        assertThat(admin.roles()).containsExactly(Role.COMPANY_ADMIN, Role.STORE_MANAGER, Role.CLERK);
    }
}
