package pl.cinerent.customer;

import java.time.LocalDateTime;

public record ReservationView(long reservationId,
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
