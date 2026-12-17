package pl.cinerent.rental;

import java.math.BigDecimal;
import org.springframework.stereotype.Repository;
import pl.cinerent.common.db.PlsqlCalls;
import pl.cinerent.rental.model.PaymentMethod;

/**
 * Rental fee paid at the counter together with the check-out. It goes through PKG_PAYMENT in the
 * same transaction as PKG_RENTAL.CHECK_OUT, so a rental is never saved with a half-recorded payment.
 */
@Repository
public class RentalFeeRepository {

    private final PlsqlCalls calls;

    public RentalFeeRepository(PlsqlCalls calls) {
        this.calls = calls;
    }

    /** @return id of the payment */
    public long pay(long rentalId, BigDecimal amount, PaymentMethod method) {
        return calls.numberFunction("pkg_payment.pay", rentalId, amount, method.name(), "RENTAL_FEE").longValue();
    }
}
