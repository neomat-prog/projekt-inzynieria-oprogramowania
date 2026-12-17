package pl.cinerent.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.context.SecurityContextHolder;
import pl.cinerent.common.db.PlsqlCalls;
import pl.cinerent.common.db.PlsqlCalls.OracleArray;
import pl.cinerent.common.events.DomainEvent;
import pl.cinerent.common.events.EventPublisher;
import pl.cinerent.common.events.EventTypes;
import pl.cinerent.common.events.Topics;
import pl.cinerent.common.security.AppUser;
import pl.cinerent.common.security.CurrentUser;
import pl.cinerent.testsupport.DemoUsers;
import pl.cinerent.testsupport.IntegrationTest;

/** Catalogue part of TC-06 and the refresh of cached availability after an event from rental-service. */
@SpringBootTest
class CatalogIT extends IntegrationTest {

    @Autowired private CatalogRepository catalog;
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
    void tc06OtherCompanySeesOnlyItsOwnStores() {
        users.login("lada@filmoteka.pl");

        assertThat(catalog.findDetails(movie("Incepcja")).orElseThrow().availability())
            .isNotEmpty()
            .allMatch(a -> a.storeName().startsWith("Filmoteka"));
    }

    @Test
    void availabilityIsRefreshedWhenCopyIsRentedOut() {
        users.login("lada.centrum@kadr.pl");
        AppUser clerk = CurrentUser.require();
        long shrek = movie("Shrek");
        assertThat(availableInCentrum(shrek)).isEqualTo(1);

        // what rental-service does: check-out in the database, then the event after commit
        long tomasz = jdbc.queryForObject("SELECT customer_id FROM v_customer WHERE card_no = 'K100020'", Long.class);
        calls.numberFunction("pkg_rental.check_out", tomasz, clerk.employeeId(), clerk.storeId(),
            new OracleArray("CINERENT.T_BARCODES", new String[] {"KDR10004"}));
        assertThat(availableInCentrum(shrek)).as("cached until the event arrives").isEqualTo(1);

        events.publish(Topics.RENTAL, clerk.storeId() + ":" + shrek, DomainEvent.of(EventTypes.RENTAL_CHECKED_OUT,
            clerk.companyId(), Map.of("barcode", "KDR10004", "movieId", shrek, "storeId", clerk.storeId())));

        await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> {
            users.login("lada.centrum@kadr.pl");
            assertThat(availableInCentrum(shrek)).isZero();
        });
        calls.numberFunction("pkg_rental.check_in", "KDR10004", clerk.storeId(), false);
    }

    private int availableInCentrum(long movieId) {
        return catalog.findDetails(movieId).orElseThrow().availability().stream()
            .filter(a -> a.storeName().equals("Kadr Centrum") && a.formatCode().equals("DVD"))
            .mapToInt(Availability::availableCopies)
            .sum();
    }

    private long movie(String title) {
        return jdbc.queryForObject("SELECT movie_id FROM movie WHERE title = ?", Long.class, title);
    }
}
