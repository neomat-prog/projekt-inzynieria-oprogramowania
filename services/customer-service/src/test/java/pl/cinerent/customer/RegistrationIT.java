package pl.cinerent.customer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import pl.cinerent.common.db.CompanyContext;
import pl.cinerent.common.db.DomainException;
import pl.cinerent.common.db.ErrorCode;
import pl.cinerent.common.db.OracleErrorTranslator;
import pl.cinerent.common.events.EventTypes;
import pl.cinerent.common.events.Topics;
import pl.cinerent.testsupport.IntegrationTest;
import pl.cinerent.testsupport.TopicReader;

/** FR-10 to FR-12: registration in the portal without a token, in the company of the portal. */
@SpringBootTest
class RegistrationIT extends IntegrationTest {

    @Autowired private RegistrationService registrations;
    @Autowired private JdbcTemplate jdbc;

    @Test
    void customerRegistersInThePortalOfTheCompany() {
        long kadr = 1;
        try (TopicReader topic = new TopicReader(KAFKA.getBootstrapServers(), Topics.CUSTOMER)) {
            RegistrationService.Registered registered = registrations.register(request(kadr, "ola.lis@example.com",
                LocalDate.now().minusYears(25)));

            assertThat(registered.cardNo()).startsWith("K");
            assertThat(CompanyContext.callAs(kadr, () -> jdbc.queryForObject(
                "SELECT last_name FROM v_customer WHERE customer_id = ?", String.class, registered.customerId())))
                .isEqualTo("Lis");
            assertThat(topic.await(r -> r.key().equals(Long.toString(registered.customerId()))).value())
                .contains(EventTypes.CUSTOMER_REGISTERED);
        }
        // the same e-mail again in the same company (customer_company_email_uix is case insensitive)
        assertThatThrownBy(() -> registrations.register(request(kadr, "OLA.LIS@example.com", LocalDate.now().minusYears(30))))
            .isInstanceOf(RuntimeException.class);
    }

    @Test
    void personYoungerThan16CannotRegister() {
        assertThatThrownBy(() -> registrations.register(request(1, "mlody@example.com", LocalDate.now().minusYears(15))))
            .satisfies(e -> assertThat(code(e)).isEqualTo(ErrorCode.TOO_YOUNG));
    }

    private static ErrorCode code(Throwable e) {
        if (e instanceof DomainException d) {
            return d.code();
        }
        return OracleErrorTranslator.translate(e).map(DomainException::code)
            .orElseThrow(() -> new AssertionError("Unexpected exception", e));
    }

    private static RegistrationRequest request(long companyId, String email, LocalDate birthDate) {
        return new RegistrationRequest(companyId, "Ola", "Lis", email, birthDate, "600700800",
            "Kinomaniak2026", false, true, true);
    }
}
