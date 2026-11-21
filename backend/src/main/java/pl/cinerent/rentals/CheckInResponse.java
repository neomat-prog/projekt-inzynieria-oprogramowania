package pl.cinerent.rentals;

import java.math.BigDecimal;
import pl.cinerent.rentals.model.CopyStatus;
import pl.cinerent.rentals.model.RentalItem;

/**
 * @param copyStatus RESERVED means: put the copy on the shelf of reservations (FR-18)
 */
public record CheckInResponse(RentalItem item, BigDecimal lateFee, CopyStatus copyStatus) {
}
