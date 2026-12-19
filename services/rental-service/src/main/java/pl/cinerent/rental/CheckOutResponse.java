package pl.cinerent.rental;

import java.math.BigDecimal;
import java.util.List;
import pl.cinerent.rental.model.Rental;
import pl.cinerent.rental.model.RentalItem;

public record CheckOutResponse(Rental rental, List<RentalItem> items, BigDecimal amountPaid) {
}
