package pl.cinerent.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import pl.cinerent.common.db.DomainException;
import pl.cinerent.common.db.ErrorCode;
import pl.cinerent.common.events.EventTypes;
import pl.cinerent.common.events.Topics;
import pl.cinerent.common.security.AppUser.Role;
import pl.cinerent.testsupport.IntegrationTest;
import pl.cinerent.testsupport.TopicReader;

/** FR-16 on the demo accounts: login of an employee and the event of a failed attempt. */
@SpringBootTest
class LoginIT extends IntegrationTest {

    @Autowired private LoginService login;

    @Test
    void clerkGetsTokenWithStoreOfTheEmployee() {
        LoginResponse response = login.login(new LoginRequest("lada.centrum@kadr.pl", PASSWORD, null));

        assertThat(response.user().role()).isEqualTo(Role.CLERK);
        assertThat(response.user().storeName()).isEqualTo("Kadr Centrum");
        assertThat(response.refreshToken()).isNotBlank();
    }

    @Test
    void wrongPasswordIsCountedAndPublished() {
        try (TopicReader topic = new TopicReader(KAFKA.getBootstrapServers(), Topics.ACCOUNT)) {
            assertThatThrownBy(() -> login.login(new LoginRequest("admin@filmoteka.pl", "wrong-password", null)))
                .isInstanceOf(DomainException.class)
                .extracting(e -> ((DomainException) e).code()).isEqualTo(ErrorCode.INVALID_CREDENTIALS);

            assertThat(topic.await(r -> r.value().contains(EventTypes.LOGIN_FAILED)).value()).contains("accountId");
        }
    }
}
