package pl.cinerent.rental;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.cinerent.common.db.DomainException;
import pl.cinerent.common.db.ErrorCode;
import pl.cinerent.common.security.AppUser;
import pl.cinerent.common.security.CurrentUser;
import pl.cinerent.rental.model.Rental;
import pl.cinerent.rental.model.RentalItem;

/**
 * Use cases UC-02 (check-out) and UC-03 (check-in). Each method is one transaction: the business
 * rules are checked by PKG_RENTAL, so a violated rule rolls back everything and no event is sent.
 */
@Service
public class RentalService {

    private final RentalRepository rentals;
    private final RentalFeeRepository fees;
    private final RentalEventPublisher events;

    public RentalService(RentalRepository rentals, RentalFeeRepository fees, RentalEventPublisher events) {
        this.rentals = rentals;
        this.fees = fees;
        this.events = events;
    }

    @Transactional
    public CheckOutResponse checkOut(CheckOutRequest req) {
        AppUser employee = requireEmployee();
        List<String> barcodes = normalize(req.barcodes());
        long rentalId = rentals.checkOut(req.customerId(), employee.employeeId(), employee.storeId(), barcodes);
        List<RentalItem> items = rentals.findItems(rentalId);
        Rental rental = RentalRepository.toRental(rentalId, items);

        BigDecimal paid = BigDecimal.ZERO;
        if (req.paymentMethod() != null && rental.amountDue().signum() > 0) {
            fees.pay(rentalId, rental.amountDue(), req.paymentMethod());
            paid = rental.amountDue();
        }
        for (RentalItem item : items) {
            events.copyRentedOut(item, employee.storeId(), employee.companyId());
        }
        return new CheckOutResponse(rental, items, paid);
    }

    @Transactional
    public CheckInResponse checkIn(String barcode, boolean damaged) {
        AppUser employee = requireEmployee();
        String code = barcode.strip().toUpperCase(Locale.ROOT);
        BigDecimal lateFee = rentals.checkIn(code, employee.storeId(), damaged);
        RentalItem item = rentals.findLastReturn(code)
            .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "Returned item not found: " + code));
        events.copyReturned(item, employee.storeId(), employee.companyId());
        return new CheckInResponse(item, lateFee);
    }

    @Transactional(readOnly = true)
    public List<OverdueItem> findOverdue(Long storeId) {
        requireEmployee();
        return rentals.findOverdue(storeId);
    }

    /** Scanner input: trimmed, upper case, duplicates removed (order kept). */
    static List<String> normalize(List<String> barcodes) {
        return barcodes.stream()
            .map(b -> b.strip().toUpperCase(Locale.ROOT))
            .filter(b -> !b.isEmpty())
            .distinct()
            .toList();
    }

    private static AppUser requireEmployee() {
        AppUser user = CurrentUser.require();
        if (user.employeeId() == null || user.storeId() == null) {
            throw new DomainException(ErrorCode.FORBIDDEN, "Only store employees can rent and return copies");
        }
        return user;
    }
}
