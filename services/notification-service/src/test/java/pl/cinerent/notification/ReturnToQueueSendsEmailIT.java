package pl.cinerent.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;

import java.math.BigDecimal;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import pl.cinerent.common.db.PlsqlCalls;
import pl.cinerent.common.events.DomainEvent;
import pl.cinerent.common.events.EventPublisher;
import pl.cinerent.common.events.EventTypes;
import pl.cinerent.common.events.Topics;
import pl.cinerent.testsupport.DemoUsers;
import pl.cinerent.testsupport.IntegrationTest;

/**
 * TC-10 of the IP report: a returned copy goes to the first customer in the queue and that
 * customer gets an e-mail as soon as the event of the return arrives, not at the periodic check.
 */
@SpringBootTest(properties = "cinerent.notifications.initial-delay-ms=600000")
class ReturnToQueueSendsEmailIT extends IntegrationTest {

    @MockitoBean private JavaMailSender mail;
    @Autowired private EventPublisher events;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private PlsqlCalls calls;

    @AfterEach
    void logout() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void tc10ReturnFulfilsQueueAndSendsEmail() {
        new DemoUsers(calls).login("lada.centrum@kadr.pl");
        long centrum = jdbc.queryForObject("SELECT store_id FROM v_store WHERE name = 'Kadr Centrum'", Long.class);
        long matrix = jdbc.queryForObject("SELECT movie_id FROM movie WHERE title = 'Matrix'", Long.class);
        long tomasz = jdbc.queryForObject("SELECT customer_id FROM v_customer WHERE card_no = 'K100020'", Long.class);
        long kadr = jdbc.queryForObject("SELECT company_id FROM v_store WHERE store_id = ?", Long.class, centrum);

        // what reservation-service and rental-service do: the only Matrix DVD in Centrum is rented by Anna
        long reservation = calls.numberFunction("pkg_reservation.reserve", tomasz, matrix, centrum, null).longValue();
        assertThat(status(reservation)).isEqualTo("PENDING");
        BigDecimal lateFee = calls.numberFunction("pkg_rental.check_in", "KDR10003", centrum, false);
        assertThat(lateFee).isPositive();
        assertThat(status(reservation)).isEqualTo("READY");

        events.publish(Topics.RENTAL, centrum + ":" + matrix, DomainEvent.of(EventTypes.COPY_RETURNED, kadr,
            Map.of("barcode", "KDR10003", "movieId", matrix, "storeId", centrum, "copyStatus", "RESERVED")));

        verify(mail, timeout(30_000)).send(argThat((SimpleMailMessage m) ->
            m.getTo() != null && m.getTo()[0].equals("t.wojcik@example.com")
                && "Film „Matrix” czeka na odbiór".equals(m.getSubject())));
    }

    private String status(long reservationId) {
        return jdbc.queryForObject("SELECT status FROM v_reservation WHERE reservation_id = ?", String.class, reservationId);
    }
}
