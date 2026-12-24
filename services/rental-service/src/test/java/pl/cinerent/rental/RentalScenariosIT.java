package pl.cinerent.rental;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Transactional;
import pl.cinerent.common.db.DomainException;
import pl.cinerent.common.db.ErrorCode;
import pl.cinerent.common.db.OracleErrorTranslator;
import pl.cinerent.common.db.PlsqlCalls;
import pl.cinerent.rental.model.CopyStatus;
import pl.cinerent.rental.model.PaymentMethod;
import pl.cinerent.testsupport.Concurrently;
import pl.cinerent.testsupport.DemoUsers;
import pl.cinerent.testsupport.IntegrationTest;

/**
 * Test scenarios TC-01..TC-08 of the IP report (section 9.5) on Oracle Free with the demo data
 * of 09_demo_data.sql. Isolation of customers and the catalogue (rest of TC-06) is tested in
 * customer-service and catalog-service. Run with: mvn verify -Pit (needs Docker).
 */
@SpringBootTest
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class RentalScenariosIT extends IntegrationTest {

    @Autowired private RentalService rentals;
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

    // ------------------------------------------------------------- single-session scenarios

    @Test
    @Order(1)
    @Transactional
    void tc01CheckOutOfTwoAvailableCopies() {
        login("lada.centrum@kadr.pl");
        long tomasz = customer("K100020");

        CheckOutResponse r = rentals.checkOut(
            new CheckOutRequest(tomasz, List.of("KDR10001", "KDR10006"), PaymentMethod.CASH));

        assertThat(r.items()).hasSize(2);
        // Incepcja DVD standard 7 x 1.00 + Diuna 4K UHD new release 2 x 5.00
        assertThat(r.rental().amountDue()).isEqualByComparingTo("17.00");
        assertThat(r.amountPaid()).isEqualByComparingTo("17.00");
        assertThat(r.items()).allMatch(i -> i.copy().barcode().startsWith("KDR"));
    }

    @Test
    @Order(2)
    @Transactional
    void tc02SixthCopyOverTheLimit() {
        login("lada.centrum@kadr.pl");
        long tomasz = customer("K100020");
        rentals.checkOut(new CheckOutRequest(tomasz,
            List.of("KDR10001", "KDR10002", "KDR10009", "KDR10011", "KDR10012"), null));

        assertThatThrownBy(() -> rentals.checkOut(new CheckOutRequest(tomasz, List.of("KDR10007"), null)))
            .satisfies(e -> assertThat(code(e)).isEqualTo(ErrorCode.LIMIT_EXCEEDED));
    }

    @Test
    @Order(3)
    @Transactional
    void tc03CustomerWithUnpaidLateFee() {
        login("lada.centrum@kadr.pl");
        long ewa = customer("K100019");
        assertThat(jdbc.queryForObject("SELECT unpaid_late_fees FROM v_customer WHERE customer_id = ?",
            BigDecimal.class, ewa)).isEqualByComparingTo("6.00");

        assertThatThrownBy(() -> rentals.checkOut(new CheckOutRequest(ewa, List.of("KDR10001"), null)))
            .satisfies(e -> assertThat(code(e)).isEqualTo(ErrorCode.UNPAID_BALANCE));
    }

    @Test
    @Order(4)
    @Transactional
    void rb09MovieRated18IsNotGivenToMinor() {
        login("lada.centrum@kadr.pl");
        long piotr = customer("K100018");

        assertThatThrownBy(() -> rentals.checkOut(new CheckOutRequest(piotr, List.of("KDR10005"), null)))
            .satisfies(e -> assertThat(code(e)).isEqualTo(ErrorCode.AGE_RATING));
    }

    @Test
    @Order(5)
    @Transactional
    void tc05LateReturnInAnotherStore() {
        login("lada.ligota@kadr.pl");

        CheckInResponse r = rentals.checkIn("KDR10003", false);   // Matrix, due 3 days ago

        assertThat(r.lateFee()).isEqualByComparingTo(new BigDecimal("6.00"));   // 3 x 2.00
        assertThat(r.item().daysLate()).isEqualTo(3);
        assertThat(r.item().copy().status()).isEqualTo(CopyStatus.AVAILABLE);
        assertThat(jdbc.queryForObject("""
            SELECT a.available_copies FROM v_availability a JOIN movie m ON m.movie_id = a.movie_id
             WHERE m.title = 'Matrix' AND a.store_name = 'Kadr Ligota' AND a.format_code = 'DVD'""",
            Integer.class)).isEqualTo(1);
    }

    @Test
    @Order(6)
    @Transactional
    void tc06CopyOfAnotherCompanyCannotBeReturned() {
        login("lada@filmoteka.pl");

        assertThatThrownBy(() -> rentals.checkIn("KDR10003", false))
            .satisfies(e -> assertThat(code(e)).isEqualTo(ErrorCode.NOT_FOUND));
        assertThat(jdbc.queryForList("SELECT barcode FROM v_overdue", String.class))
            .noneMatch(barcode -> barcode.startsWith("KDR"));
    }

    @Test
    @Order(7)
    @Transactional
    void tc07ReturnBeforeOrOnTheDueDateCostsNothing() {
        login("lada.centrum@kadr.pl");
        rentals.checkOut(new CheckOutRequest(customer("K100020"), List.of("KDR10001"), null));

        CheckInResponse r = rentals.checkIn("KDR10001", false);

        assertThat(r.lateFee()).isEqualByComparingTo("0");
        assertThat(r.item().daysLate()).isZero();
    }

    // ------------------------------------------------------------- two sessions (committed)

    @Test
    @Order(20)
    void tc04SameCopyAtTwoCountersAtOnce() throws Exception {
        long tomasz = asUser("lada.centrum@kadr.pl", () -> customer("K100020"));
        long anna = asUser("lada.centrum@kadr.pl", () -> customer("K100017"));

        List<Object> results = Concurrently.run(
            () -> asUser("lada.centrum@kadr.pl",
                () -> rentals.checkOut(new CheckOutRequest(tomasz, List.of("KDR10012"), null))),
            () -> asUser("kierownik.centrum@kadr.pl",
                () -> rentals.checkOut(new CheckOutRequest(anna, List.of("KDR10012"), null))));

        assertThat(results).filteredOn(CheckOutResponse.class::isInstance).hasSize(1);
        assertThat(results).filteredOn(Throwable.class::isInstance).hasSize(1)
            .allSatisfy(e -> assertThat(code((Throwable) e)).isIn(ErrorCode.NOT_AVAILABLE, ErrorCode.ROW_LOCKED));

        asUser("lada.centrum@kadr.pl", () -> rentals.checkIn("KDR10012", false));
    }

    @Test
    @Order(21)
    void tc08ConcurrentCheckOutsNearTheLimit() throws Exception {
        long tomasz = asUser("lada.centrum@kadr.pl", () -> customer("K100020"));
        List<String> first = List.of("KDR10001", "KDR10002", "KDR10009", "KDR10011");
        asUser("lada.centrum@kadr.pl", () -> rentals.checkOut(new CheckOutRequest(tomasz, first, null)));

        List<Object> results = Concurrently.run(
            () -> asUser("lada.centrum@kadr.pl",
                () -> rentals.checkOut(new CheckOutRequest(tomasz, List.of("KDR10007"), null))),
            () -> asUser("kierownik.centrum@kadr.pl",
                () -> rentals.checkOut(new CheckOutRequest(tomasz, List.of("KDR10008"), null))));

        assertThat(results).filteredOn(CheckOutResponse.class::isInstance).hasSize(1);
        assertThat(results).filteredOn(Throwable.class::isInstance).hasSize(1)
            .allSatisfy(e -> assertThat(code((Throwable) e)).isEqualTo(ErrorCode.LIMIT_EXCEEDED));
        assertThat(asUser("lada.centrum@kadr.pl", () -> jdbc.queryForObject(
            "SELECT open_items FROM v_customer WHERE customer_id = ?", Integer.class, tomasz))).isEqualTo(5);

        for (String barcode : List.of("KDR10001", "KDR10002", "KDR10009", "KDR10011", "KDR10007", "KDR10008")) {
            asUser("lada.centrum@kadr.pl", () -> {
                try {
                    return rentals.checkIn(barcode, false);
                } catch (RuntimeException e) {
                    return null;   // the copy that was not rented
                }
            });
        }
    }

    /**
     * ZBD 12.5: after all scenarios (check-outs, returns with fees, rolled-back transactions,
     * concurrent attempts) the totals kept by the compensating triggers equal the values
     * computed from RENTAL_ITEM and PAYMENT.
     */
    @Test
    @Order(100)
    void denormalizedCustomerTotalsMatchTheItemsAndPayments() throws Exception {
        for (String user : List.of("lada.centrum@kadr.pl", "lada@filmoteka.pl")) {
            assertThat(asUser(user, () -> calls.numberFunction("pkg_maintenance.reconcile_customer_totals", "N")))
                .as("customers with wrong totals in the company of " + user)
                .isEqualByComparingTo("0");
        }
    }

    // ------------------------------------------------------------- helpers

    private void login(String email) {
        users.login(email);
    }

    private <T> T asUser(String email, Callable<T> action) throws Exception {
        return users.as(email, action);
    }

    private long customer(String cardNo) {
        return jdbc.queryForObject("SELECT customer_id FROM v_customer WHERE card_no = ?", Long.class, cardNo);
    }

    private ErrorCode code(Throwable e) {
        if (e instanceof DomainException d) {
            return d.code();
        }
        return OracleErrorTranslator.translate(e)
            .map(DomainException::code)
            .orElseThrow(() -> new AssertionError("Unexpected exception", e));
    }
}
