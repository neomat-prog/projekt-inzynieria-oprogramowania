package pl.cinerent.payments;

import java.math.BigDecimal;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import pl.cinerent.common.db.PlsqlCalls;

@Repository
public class PaymentRepository {

    public record UnpaidLateFee(long rentalId, BigDecimal amount) {
    }

    private final JdbcTemplate jdbc;
    private final PlsqlCalls calls;

    public PaymentRepository(JdbcTemplate jdbc, PlsqlCalls calls) {
        this.jdbc = jdbc;
        this.calls = calls;
    }

    /** PKG_PAYMENT.PAY: returns the id of the payment. */
    public long pay(long rentalId, BigDecimal amount, PaymentMethod method, PaymentType type) {
        return calls.numberFunction("pkg_payment.pay", rentalId, amount, method.name(), type.name()).longValue();
    }

    /** Rentals of the customer with late fees not paid yet (view V_RENTAL_BALANCE). */
    public List<UnpaidLateFee> findUnpaidLateFees(long customerId) {
        return jdbc.query("""
            SELECT rental_id, unpaid_late_fees
              FROM v_rental_balance
             WHERE customer_id = ? AND unpaid_late_fees > 0
             ORDER BY rental_id""",
            (rs, i) -> new UnpaidLateFee(rs.getLong("rental_id"), rs.getBigDecimal("unpaid_late_fees")),
            customerId);
    }
}
