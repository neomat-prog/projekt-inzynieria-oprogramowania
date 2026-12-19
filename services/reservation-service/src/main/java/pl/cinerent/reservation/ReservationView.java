package pl.cinerent.reservation;

import java.time.LocalDateTime;

/** Reservation as read from V_RESERVATION; barcode and expiresAt are set when it is READY. */
public record ReservationView(long reservationId,
                              long customerId,
                              long movieId,
                              String title,
                              long storeId,
                              String storeName,
                              String formatCode,
                              String barcode,
                              String status,
                              LocalDateTime reservedAt,
                              LocalDateTime expiresAt) {
}
