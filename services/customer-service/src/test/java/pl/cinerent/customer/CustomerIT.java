package pl.cinerent.customer;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.core.context.SecurityContextHolder;
import pl.cinerent.common.db.PlsqlCalls;
import pl.cinerent.common.events.EventPublisher;
import pl.cinerent.common.events.EventTypes;
import pl.cinerent.common.events.Topics;
import pl.cinerent.common.security.CurrentUser;
import pl.cinerent.testsupport.DemoUsers;
import pl.cinerent.testsupport.IntegrationTest;
import pl.cinerent.testsupport.TopicReader;

/** Customer part of TC-06 (isolation of companies) and the CustomerBlocked event of FR-14. */
@SpringBootTest
class CustomerIT extends IntegrationTest {

    @Autowired private CustomerService service;
    @Autowired private CustomerRepository customers;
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
    void tc06OtherCompanySeesOnlyItsOwnCustomers() {
        users.login("lada@filmoteka.pl");

        assertThat(customers.search("Nowak")).isEmpty();
        assertThat(service.byCard("K100017").customer().lastName()).isEqualTo("Wiśniewski");
    }

    @Test
    void cardShowsOpenItemsAndReservationsToCollect() {
        users.login("lada.centrum@kadr.pl");

        CustomerDetails anna = service.byCard("k100017");

        assertThat(anna.openItems()).extracting(i -> i.copy().barcode()).containsExactly("KDR10003");
        assertThat(anna.readyReservations()).extracting(ReservationView::barcode).containsExactly("KDR10010");
    }

    @Test
    void blockingCustomerPublishesEvent() {
        users.login("kierownik.centrum@kadr.pl");
        long ewa = service.byCard("K100019").customer().customerId();

        try (TopicReader topic = new TopicReader(KAFKA.getBootstrapServers(), Topics.CUSTOMER)) {
            assertThat(service.setBlocked(ewa, true).blocked()).isTrue();

            var record = topic.await(r -> r.key().equals(Long.toString(ewa)));
            assertThat(record.value()).contains(EventTypes.CUSTOMER_BLOCKED);
            assertThat(new String(record.headers().lastHeader(EventPublisher.COMPANY_HEADER).value()))
                .isEqualTo(CurrentUser.require().companyId().toString());
        } finally {
            service.setBlocked(ewa, false);
        }
    }
}
