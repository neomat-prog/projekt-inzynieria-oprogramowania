package pl.cinerent.it;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.oracle.OracleContainer;
import org.testcontainers.utility.MountableFile;
import pl.cinerent.catalog.CatalogRepository;
import pl.cinerent.catalog.CatalogSearch;
import pl.cinerent.catalog.MovieSummary;
import pl.cinerent.common.db.DomainException;
import pl.cinerent.common.db.ErrorCode;
import pl.cinerent.common.db.OracleErrorTranslator;
import pl.cinerent.common.security.LoginRequest;
import pl.cinerent.common.security.LoginService;
import pl.cinerent.customers.CustomerRepository;
import pl.cinerent.customers.CustomerView;
import pl.cinerent.payments.PaymentMethod;
import pl.cinerent.rentals.CheckInResponse;
import pl.cinerent.rentals.CheckOutRequest;
import pl.cinerent.rentals.CheckOutResponse;
import pl.cinerent.rentals.RentalService;
import pl.cinerent.rentals.model.CopyStatus;

/**
 * Test scenarios TC-01 … TC-08 of the IP report (section 9.5) on Oracle Free in a container,
 * with the database installed by db/install.sh and the demo data of 09_demo_data.sql.
 * Run with: mvn verify -Pit   (needs Docker)
 */
@SpringBootTest(properties = "cinerent.notifications.enabled=false")
@Testcontainers
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class RentalScenariosIT {

    private static final String PASSWORD = "Cinerent2026!";

    @Container
    static final OracleContainer ORACLE = new OracleContainer("gvenzl/oracle-free:23-slim-faststart")
        .withEnv("TZ", "Europe/Warsaw")
        .withCopyFileToContainer(MountableFile.forHostPath(Path.of("../db"), 0755), "/opt/cinerent/db")
        .withCopyFileToContainer(MountableFile.forHostPath(Path.of("../db/docker/01_cinerent_init.sh"), 0755),
            "/container-entrypoint-initdb.d/01_cinerent_init.sh")
        .withStartupTimeout(Duration.ofMinutes(10));

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", ORACLE::getJdbcUrl);
        registry.add("spring.datasource.username", () -> "cinerent_app");
        registry.add("spring.datasource.password", () -> "App_Cinerent_2026");
    }

    @Autowired private LoginService loginService;
    @Autowired private JwtDecoder jwtDecoder;
    @Autowired private RentalService rentals;
    @Autowired private CustomerRepository customers;
    @Autowired private CatalogRepository catalog;
    @Autowired private OracleErrorTranslator translator;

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
        CustomerView ewa = customers.findByCard("K100019").orElseThrow();
        assertThat(ewa.unpaidLateFees()).isEqualByComparingTo("6.00");

        assertThatThrownBy(() -> rentals.checkOut(new CheckOutRequest(ewa.customerId(), List.of("KDR10001"), null)))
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
        assertThat(r.copyStatus()).isEqualTo(CopyStatus.AVAILABLE);
        MovieSummary matrixInLigota = catalog.search(new CatalogSearch("Matrix", null, store("Kadr Ligota"), "DVD", false))
            .get(0);
        assertThat(matrixInLigota.availableCopies()).isEqualTo(1);
    }

    @Test
    @Order(6)
    @Transactional
    void tc06CompanyDataIsIsolated() {
        login("lada@filmoteka.pl");

        assertThat(customers.search("Nowak")).isEmpty();
        assertThat(customers.findByCard("K100017")).get()
            .extracting(CustomerView::lastName).isEqualTo("Wiśniewski");
        assertThatThrownBy(() -> rentals.checkIn("KDR10003", false))
            .satisfies(e -> assertThat(code(e)).isEqualTo(ErrorCode.NOT_FOUND));
        assertThat(catalog.findDetails(movieId("Incepcja")).orElseThrow().availability())
            .allMatch(a -> a.storeName().startsWith("Filmoteka"));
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

        List<Object> results = concurrently(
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

        List<Object> results = concurrently(
            () -> asUser("lada.centrum@kadr.pl",
                () -> rentals.checkOut(new CheckOutRequest(tomasz, List.of("KDR10007"), null))),
            () -> asUser("kierownik.centrum@kadr.pl",
                () -> rentals.checkOut(new CheckOutRequest(tomasz, List.of("KDR10008"), null))));

        assertThat(results).filteredOn(CheckOutResponse.class::isInstance).hasSize(1);
        assertThat(results).filteredOn(Throwable.class::isInstance).hasSize(1)
            .allSatisfy(e -> assertThat(code((Throwable) e)).isEqualTo(ErrorCode.LIMIT_EXCEEDED));
        assertThat(asUser("lada.centrum@kadr.pl", () -> customers.findById(tomasz).orElseThrow().openItems()))
            .isEqualTo(5);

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

    // ------------------------------------------------------------- helpers

    private void login(String email) {
        String token = loginService.login(new LoginRequest(email, PASSWORD, null)).token();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwtDecoder.decode(token)));
    }

    private <T> T asUser(String email, Callable<T> action) throws Exception {
        Authentication previous = SecurityContextHolder.getContext().getAuthentication();
        try {
            login(email);
            return action.call();
        } finally {
            SecurityContextHolder.getContext().setAuthentication(previous);
        }
    }

    @SafeVarargs
    private List<Object> concurrently(Callable<Object>... actions) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(actions.length);
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<Future<Object>> futures = new ArrayList<>();
            for (Callable<Object> action : actions) {
                futures.add(pool.submit(() -> {
                    start.await();
                    try {
                        return action.call();
                    } catch (Exception e) {
                        return e;
                    } finally {
                        SecurityContextHolder.clearContext();
                    }
                }));
            }
            start.countDown();
            List<Object> results = new ArrayList<>();
            for (Future<Object> f : futures) {
                results.add(f.get());
            }
            return results;
        } finally {
            pool.shutdown();
        }
    }

    private long customer(String cardNo) {
        return customers.findByCard(cardNo).orElseThrow().customerId();
    }

    private long store(String name) {
        return catalog.stores().stream().filter(s -> s.name().equals(name)).findFirst().orElseThrow().storeId();
    }

    private long movieId(String title) {
        return catalog.search(new CatalogSearch(title, null, null, null, false)).get(0).movieId();
    }

    private ErrorCode code(Throwable e) {
        if (e instanceof DomainException d) {
            return d.code();
        }
        return translator.findSqlException(e)
            .flatMap(translator::toDomainException)
            .map(DomainException::code)
            .orElseThrow(() -> new AssertionError("Unexpected exception", e));
    }
}
