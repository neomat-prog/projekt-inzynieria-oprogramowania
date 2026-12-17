package pl.cinerent.customer;

import java.util.List;

/** Step 1 of UC-02: customer, open items and reservations ready to collect. */
public record CustomerDetails(CustomerView customer, List<RentalItemView> openItems,
                              List<ReservationView> readyReservations) {
}
