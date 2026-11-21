package pl.cinerent.rentals;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Open item after the due date (view V_OVERDUE). */
public record OverdueItem(long rentalId,
                          long storeId,
                          long customerId,
                          String cardNo,
                          String customerName,
                          String phoneNumber,
                          String barcode,
                          String title,
                          String formatCode,
                          LocalDate dueDate,
                          int daysOverdue,
                          BigDecimal lateFeeSoFar) {
}
