package pl.cinerent.customers;

import java.util.List;
import pl.cinerent.rentals.model.RentalItem;

/** Step 1 of UC-02: customer, open items and reservations ready to collect. */
public record CustomerDetails(CustomerView customer, List<RentalItem> openItems,
                              List<ReservationView> readyReservations) {
}
