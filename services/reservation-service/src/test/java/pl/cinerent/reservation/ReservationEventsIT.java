package pl.cinerent.reservation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.context.SecurityContextHolder;
import pl.cinerent.common.db.PlsqlCalls;
import pl.cinerent.common.events.DomainEvent;
import pl.cinerent.common.events.EventPublisher;
import pl.cinerent.common.events.EventTypes;
import pl.cinerent.common.events.Topics;
import pl.cinerent.testsupport.Concurrently;
import pl.cinerent.testsupport.DemoUsers;
import pl.cinerent.testsupport.IntegrationTest;
import pl.cinerent.testsupport.TopicReader;

/**
 * TC-09 and TC-11 of the IP report: the race for the last copy is decided in the database, and
 * an event from customer-service makes this service cancel the reservations of a blocked customer.
 */
@SpringBootTest
class ReservationEventsIT extends IntegrationTest {

    private static final String CLERK = "lada.centrum@kadr.pl";
    private static final String MANAGER = "kierownik.centrum@kadr.pl";

    @Autowired private ReservationService reservations;
    @Autowired private EventPublisher events;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private PlsqlCalls calls;

    private DemoUsers users;

    @BeforeEach
    void users() {
        users = new DemoUsers(calls);
    }

    @AfterEach
    void logout() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void tc09LastCopyReservedTwiceAtOnce() throws Exception {
        long shrek = movie("Shrek");
        long centrum = users.as(CLERK, () -> store("Kadr Centrum"));
        long tomasz = users.as(CLERK, () -> customer("K100020"));
        long piotr = users.as(CLERK, () -> customer("K100018"));

        try (TopicReader topic = new TopicReader(KAFKA.getBootstrapServers(), Topics.RESERVATION)) {
            List<Object> results = Concurrently.run(
                () -> users.as(CLERK, () -> reservations.reserve(new ReserveRequest(tomasz, shrek, centrum, null))),
                () -> users.as(MANAGER, () -> reservations.reserve(new ReserveRequest(piotr, shrek, centrum, null))));

            assertThat(results).allMatch(ReservationView.class::isInstance);
            List<ReservationView> made = results.stream().map(ReservationView.class::cast).toList();
            assertThat(made).extracting(ReservationView::status).containsExactlyInAnyOrder("READY", "PENDING");
            assertThat(made).filteredOn(r -> r.status().equals("READY")).singleElement()
                .extracting(ReservationView::barcode).isEqualTo("KDR10004");

            for (ReservationView r : made) {
                topic.await(record -> record.value().contains("\"reservationId\":" + r.reservationId())
                    && record.value().contains(EventTypes.RESERVATION_CREATED));
            }

            // the waiting one first, otherwise cancelling READY would hand the copy over to it
            ReservationView pending = made.stream().filter(r -> r.status().equals("PENDING")).findFirst().orElseThrow();
            ReservationView ready = made.stream().filter(r -> r.status().equals("READY")).findFirst().orElseThrow();
            users.as(CLERK, () -> reservations.cancel(pending.reservationId()));
            users.as(CLERK, () -> reservations.cancel(ready.reservationId()));
        }
    }

    @Test
    void tc11BlockedCustomerLosesReservations() throws Exception {
        long anna = users.as(MANAGER, () -> customer("K100017"));
        long kadr = users.as(MANAGER, () -> jdbc.queryForObject(
            "SELECT company_id FROM v_customer WHERE customer_id = ?", Long.class, anna));
        assertThat(users.as(MANAGER, () -> status(anna))).containsExactly("READY");

        // what customer-service does when a manager blocks the customer
        users.as(MANAGER, () -> {
            calls.procedure("pkg_customer.set_blocked", anna, "Y");
            events.publish(Topics.CUSTOMER, Long.toString(anna),
                DomainEvent.of(EventTypes.CUSTOMER_BLOCKED, kadr, Map.of("customerId", anna)));
            return null;
        });

        try {
            await().atMost(Duration.ofSeconds(30)).untilAsserted(() ->
                assertThat(users.as(MANAGER, () -> status(anna))).containsExactly("CANCELLED"));
            // the Interstellar copy KDR10010 is back on the shelf
            assertThat(users.as(MANAGER, () -> jdbc.queryForObject("""
                SELECT available_copies FROM v_availability
                 WHERE movie_id = ? AND store_name = 'Kadr Centrum' AND format_code = 'BLU'""",
                Integer.class, movie("Interstellar")))).isEqualTo(1);
        } finally {
            users.as(MANAGER, () -> {
                calls.procedure("pkg_customer.set_blocked", anna, "N");
                return null;
            });
        }
    }

    private List<String> status(long customerId) {
        return jdbc.queryForList("SELECT status FROM v_reservation WHERE customer_id = ? AND movie_id = ?",
            String.class, customerId, movie("Interstellar"));
    }

    private long movie(String title) {
        return jdbc.queryForObject("SELECT movie_id FROM movie WHERE title = ?", Long.class, title);
    }

    private long store(String name) {
        return jdbc.queryForObject("SELECT store_id FROM v_store WHERE name = ?", Long.class, name);
    }

    private long customer(String cardNo) {
        return jdbc.queryForObject("SELECT customer_id FROM v_customer WHERE card_no = ?", Long.class, cardNo);
    }
}
