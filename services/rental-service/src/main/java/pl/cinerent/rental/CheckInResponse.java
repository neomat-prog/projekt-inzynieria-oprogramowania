package pl.cinerent.rental;

import java.math.BigDecimal;
import pl.cinerent.rental.model.RentalItem;

/** item.copy().status() RESERVED means: put the copy on the shelf of reservations (FR-18). */
public record CheckInResponse(RentalItem item, BigDecimal lateFee) {
}
