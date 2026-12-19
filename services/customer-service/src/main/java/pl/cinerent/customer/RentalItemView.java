package pl.cinerent.customer;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** Open item of the customer, read from V_RENTAL_ITEMS (the rental area belongs to rental-service). */
public record RentalItemView(long rentalId,
                             Copy copy,
                             long movieId,
                             String title,
                             String formatCode,
                             LocalDateTime rentedAt,
                             LocalDate dueDate,
                             LocalDateTime returnedAt,
                             BigDecimal fee,
                             BigDecimal lateFee,
                             Integer daysLate,
                             long customerId,
                             String customerCardNo,
                             String customerName) {

    public record Copy(long id, String barcode, String status) {
    }
}
