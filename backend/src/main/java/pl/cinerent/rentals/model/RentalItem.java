package pl.cinerent.rentals.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** Copy in a rental: the item as read from view V_RENTAL_ITEMS. */
public record RentalItem(long rentalId,
                         MediaCopy copy,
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
}
