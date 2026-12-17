package pl.cinerent.customer;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import pl.cinerent.common.db.PlsqlCalls;

/** Reads go through views, writes through PKG_CUSTOMER; VPD limits both to the company of the user. */
@Repository
public class CustomerRepository {

    private static final String COLUMNS = """
        customer_id, card_no, first_name, last_name, email, phone_number, birth_date, age,
        is_blocked, unpaid_late_fees, outstanding_balance, open_items, ready_reservations""";

    private final JdbcTemplate jdbc;
    private final PlsqlCalls calls;

    public CustomerRepository(JdbcTemplate jdbc, PlsqlCalls calls) {
        this.jdbc = jdbc;
        this.calls = calls;
    }

    public Optional<CustomerView> findById(long customerId) {
        return jdbc.query("SELECT " + COLUMNS + " FROM v_customer WHERE customer_id = ?",
            CustomerRepository::map, customerId).stream().findFirst();
    }

    public Optional<CustomerView> findByCard(String cardNo) {
        return jdbc.query("SELECT " + COLUMNS + " FROM v_customer WHERE card_no = ?",
            CustomerRepository::map, cardNo.trim().toUpperCase(Locale.ROOT)).stream().findFirst();
    }

    /** FR-11: search by card number, last name or phone (UC-02, step 1a). */
    public List<CustomerView> search(String query) {
        String q = query.trim();
        String digits = q.replaceAll("[^0-9+]", "");
        // no digits -> NULL pattern matches nothing; '' || '%' would be '%' in Oracle and match every phone
        return jdbc.query("SELECT " + COLUMNS + """
             FROM v_customer
            WHERE card_no = UPPER(?)
               OR UPPER(last_name) LIKE UPPER(?) || '%'
               OR phone_number LIKE ?
            ORDER BY last_name, first_name
            FETCH FIRST 20 ROWS ONLY""", CustomerRepository::map, q, q, digits.isEmpty() ? null : digits + "%");
    }

    public List<RentalItemView> findOpenItems(long customerId) {
        return jdbc.query("""
            SELECT rental_id, customer_id, card_no, first_name, last_name, rented_at, copy_id, barcode,
                   copy_status, movie_id, title, format_code, due_date, returned_at, fee, late_fee, days_late
              FROM v_rental_items
             WHERE customer_id = ? AND returned_at IS NULL
             ORDER BY due_date""",
            (rs, i) -> new RentalItemView(
                rs.getLong("rental_id"),
                new RentalItemView.Copy(rs.getLong("copy_id"), rs.getString("barcode"), rs.getString("copy_status")),
                rs.getLong("movie_id"),
                rs.getString("title"),
                rs.getString("format_code"),
                toLocalDateTime(rs.getTimestamp("rented_at")),
                rs.getDate("due_date").toLocalDate(),
                toLocalDateTime(rs.getTimestamp("returned_at")),
                rs.getBigDecimal("fee"),
                rs.getBigDecimal("late_fee"),
                rs.getObject("days_late", Integer.class),
                rs.getLong("customer_id"),
                rs.getString("card_no"),
                rs.getString("first_name") + " " + rs.getString("last_name")),
            customerId);
    }

    /** FR-14: manual block by a manager (PKG_CUSTOMER.SET_BLOCKED). */
    public void setBlocked(long customerId, boolean blocked) {
        calls.procedure("pkg_customer.set_blocked", customerId, blocked ? "Y" : "N");
    }

    public List<ReservationView> findReservations(long customerId, String status) {
        return jdbc.query("""
            SELECT reservation_id, movie_id, title, store_id, store_name, format_code, barcode,
                   status, reserved_at, expires_at
              FROM v_reservation
             WHERE customer_id = ? AND status = ?
             ORDER BY reserved_at""",
            (rs, i) -> new ReservationView(
                rs.getLong("reservation_id"),
                rs.getLong("movie_id"),
                rs.getString("title"),
                rs.getLong("store_id"),
                rs.getString("store_name"),
                rs.getString("format_code"),
                rs.getString("barcode"),
                rs.getString("status"),
                toLocalDateTime(rs.getTimestamp("reserved_at")),
                toLocalDateTime(rs.getTimestamp("expires_at"))),
            customerId, status);
    }

    private static CustomerView map(ResultSet rs, int i) throws SQLException {
        return new CustomerView(
            rs.getLong("customer_id"),
            rs.getString("card_no"),
            rs.getString("first_name"),
            rs.getString("last_name"),
            rs.getString("email"),
            rs.getString("phone_number"),
            rs.getDate("birth_date").toLocalDate(),
            rs.getInt("age"),
            "Y".equals(rs.getString("is_blocked")),
            rs.getBigDecimal("unpaid_late_fees"),
            rs.getBigDecimal("outstanding_balance"),
            rs.getInt("open_items"),
            rs.getInt("ready_reservations"));
    }

    private static LocalDateTime toLocalDateTime(Timestamp ts) {
        return ts == null ? null : ts.toLocalDateTime();
    }
}
