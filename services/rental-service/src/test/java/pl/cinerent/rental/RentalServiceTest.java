package pl.cinerent.rental;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import pl.cinerent.common.db.DomainException;
import pl.cinerent.common.db.ErrorCode;
import pl.cinerent.rental.model.CopyStatus;
import pl.cinerent.rental.model.MediaCopy;
import pl.cinerent.rental.model.PaymentMethod;
import pl.cinerent.rental.model.RentalItem;

class RentalServiceTest {

    private final RentalRepository rentals = mock(RentalRepository.class);
    private final RentalFeeRepository fees = mock(RentalFeeRepository.class);
    private final RentalEventPublisher events = mock(RentalEventPublisher.class);
    private final RentalService service = new RentalService(rentals, fees, events);

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void checkOutUsesEmployeeAndStoreFromTokenAndRecordsPayment() {
        loginEmployee(21L, 3L);
        when(rentals.checkOut(1017L, 21L, 3L, List.of("KDR10001", "KDR10006"))).thenReturn(500L);
        when(rentals.findItems(500L)).thenReturn(List.of(
            item("KDR10001", "7.00"), item("KDR10006", "10.00")));

        CheckOutResponse response = service.checkOut(
            new CheckOutRequest(1017L, List.of(" kdr10001", "KDR10006", "KDR10001 "), PaymentMethod.CARD));

        assertThat(response.rental().id()).isEqualTo(500L);
        assertThat(response.rental().amountDue()).isEqualByComparingTo("17.00");
        assertThat(response.amountPaid()).isEqualByComparingTo("17.00");
        verify(fees).pay(500L, new BigDecimal("17.00"), PaymentMethod.CARD);
        verify(events, times(2)).copyRentedOut(any(), eq(3L), eq(1L));
    }

    @Test
    void checkOutWithoutPaymentLeavesFeeUnpaid() {
        loginEmployee(21L, 3L);
        when(rentals.checkOut(anyLong(), anyLong(), anyLong(), any())).thenReturn(501L);
        when(rentals.findItems(501L)).thenReturn(List.of(item("KDR10001", "7.00")));

        CheckOutResponse response = service.checkOut(new CheckOutRequest(1017L, List.of("KDR10001"), null));

        assertThat(response.amountPaid()).isZero();
        verify(fees, never()).pay(anyLong(), any(), any());
    }

    @Test
    void checkInReturnsLateFeeAndCopyStatus() {
        loginEmployee(21L, 4L);
        when(rentals.checkIn("KDR10003", 4L, false)).thenReturn(new BigDecimal("6.00"));
        when(rentals.findLastReturn("KDR10003")).thenReturn(Optional.of(item("KDR10003", "7.00")));

        CheckInResponse response = service.checkIn("kdr10003", false);

        assertThat(response.lateFee()).isEqualByComparingTo("6.00");
        assertThat(response.item().copy().status()).isEqualTo(CopyStatus.AVAILABLE);
        verify(events).copyReturned(response.item(), 4L, 1L);
    }

    @Test
    void ruleViolatedInDatabaseSendsNoEvent() {
        loginEmployee(21L, 3L);
        when(rentals.checkOut(anyLong(), anyLong(), anyLong(), any()))
            .thenThrow(new DomainException(ErrorCode.LIMIT_EXCEEDED, "Rental limit exceeded (5)"));

        assertThatThrownBy(() -> service.checkOut(new CheckOutRequest(1017L, List.of("KDR10001"), null)))
            .isInstanceOf(DomainException.class);
        verify(events, never()).copyRentedOut(any(), anyLong(), anyLong());
    }

    @Test
    void customerAccountCannotRent() {
        Jwt jwt = Jwt.withTokenValue("t").header("alg", "HS256").subject("9")
            .claim("companyId", 1L).claim("role", "CUSTOMER").claim("customerId", 1017L)
            .issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(60)).build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));

        assertThatThrownBy(() -> service.checkOut(new CheckOutRequest(1017L, List.of("KDR10001"), null)))
            .isInstanceOf(DomainException.class)
            .extracting(e -> ((DomainException) e).code()).isEqualTo(ErrorCode.FORBIDDEN);
    }

    @Test
    void normalizeRemovesBlanksAndDuplicates() {
        assertThat(RentalService.normalize(List.of("a1", " A1 ", "", "b2"))).containsExactly("A1", "B2");
    }

    private static void loginEmployee(long employeeId, long storeId) {
        Jwt jwt = Jwt.withTokenValue("t").header("alg", "HS256").subject("2")
            .claim("companyId", 1L).claim("role", "CLERK")
            .claim("employeeId", employeeId).claim("storeId", storeId)
            .issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(60)).build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
    }

    private static RentalItem item(String barcode, String fee) {
        return new RentalItem(500L, new MediaCopy(1L, barcode, CopyStatus.AVAILABLE), 1L, "Film", "DVD",
            LocalDateTime.now(), LocalDate.now().plusDays(7), null, new BigDecimal(fee), BigDecimal.ZERO,
            null, 1017L, "K100017", "Anna Nowak");
    }
}
