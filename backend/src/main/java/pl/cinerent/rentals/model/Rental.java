package pl.cinerent.rentals.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Rental with the derived amount due (sum of fees and late fees of its items). */
public record Rental(long id, LocalDateTime rentedAt, BigDecimal amountDue) {
}
