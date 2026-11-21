package pl.cinerent.payments;

import java.math.BigDecimal;
import java.sql.Types;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.SqlOutParameter;
import org.springframework.jdbc.core.SqlParameter;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.simple.SimpleJdbcCall;
import org.springframework.stereotype.Repository;

@Repository
public class PaymentRepository {

    private final JdbcTemplate jdbc;
    private final SimpleJdbcCall payCall;

    public PaymentRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
        this.payCall = new SimpleJdbcCall(jdbc)
            .withCatalogName("pkg_payment")
            .withFunctionName("pay")
            .withoutProcedureColumnMetaDataAccess()
            .declareParameters(
                new SqlOutParameter("return", Types.NUMERIC),
                new SqlParameter("p_rental_id", Types.NUMERIC),
                new SqlParameter("p_amount", Types.NUMERIC),
                new SqlParameter("p_method", Types.VARCHAR),
                new SqlParameter("p_payment_type", Types.VARCHAR));
    }

    /** PKG_PAYMENT.PAY: returns the id of the payment. */
    public long pay(long rentalId, BigDecimal amount, PaymentMethod method, PaymentType type) {
        BigDecimal id = payCall.executeFunction(BigDecimal.class, new MapSqlParameterSource()
            .addValue("p_rental_id", rentalId)
            .addValue("p_amount", amount)
            .addValue("p_method", method.name())
            .addValue("p_payment_type", type.name()));
        return id.longValue();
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

    public record UnpaidLateFee(long rentalId, BigDecimal amount) {
    }
}
