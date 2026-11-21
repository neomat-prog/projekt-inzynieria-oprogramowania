package pl.cinerent.rentals;

import java.math.BigDecimal;
import java.util.List;
import pl.cinerent.rentals.model.Rental;
import pl.cinerent.rentals.model.RentalItem;

public record CheckOutResponse(Rental rental, List<RentalItem> items, BigDecimal amountPaid) {
}
