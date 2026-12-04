package pl.cinerent.rentals;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import pl.cinerent.common.db.PlsqlCalls;
import pl.cinerent.common.db.PlsqlCalls.OracleArray;
import pl.cinerent.rentals.model.CopyStatus;
import pl.cinerent.rentals.model.MediaCopy;
import pl.cinerent.rentals.model.Rental;
import pl.cinerent.rentals.model.RentalItem;

/**
 * Writes go through PKG_RENTAL (one call = one transaction step in the database);
 * reads use the views V_RENTAL_ITEMS and V_OVERDUE.
 */
@Repository
public class RentalRepository {

    private static final String BARCODES_TYPE = "CINERENT.T_BARCODES";

    private static final String ITEM_COLUMNS = """
        rental_id, customer_id, card_no, first_name, last_name, rented_at, copy_id, barcode,
        copy_status, movie_id, title, format_code, due_date, returned_at, fee, late_fee, days_late""";

    static final RowMapper<RentalItem> ITEM_MAPPER = (rs, i) -> new RentalItem(
        rs.getLong("rental_id"),
        new MediaCopy(rs.getLong("copy_id"), rs.getString("barcode"),
            CopyStatus.valueOf(rs.getString("copy_status"))),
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
        rs.getString("first_name") + " " + rs.getString("last_name"));

    private final JdbcTemplate jdbc;
    private final PlsqlCalls calls;

    public RentalRepository(JdbcTemplate jdbc, PlsqlCalls calls) {
        this.jdbc = jdbc;
        this.calls = calls;
    }

    /** PKG_RENTAL.CHECK_OUT: returns the id of the new rental. */
    public long checkOut(long customerId, long employeeId, long storeId, List<String> barcodes) {
        return calls.numberFunction("pkg_rental.check_out", customerId, employeeId, storeId,
            new OracleArray(BARCODES_TYPE, barcodes.toArray(String[]::new))).longValue();
    }

    /** PKG_RENTAL.CHECK_IN: returns the late fee. */
    public BigDecimal checkIn(String barcode, long storeId, boolean damaged) {
        return calls.numberFunction("pkg_rental.check_in", barcode, storeId, damaged);
    }

    public List<RentalItem> findItems(long rentalId) {
        return jdbc.query("SELECT " + ITEM_COLUMNS + " FROM v_rental_items WHERE rental_id = ? ORDER BY title",
            ITEM_MAPPER, rentalId);
    }

    /** Item closed by the latest return of the copy. */
    public Optional<RentalItem> findLastReturn(String barcode) {
        return jdbc.query("SELECT " + ITEM_COLUMNS + """
             FROM v_rental_items
            WHERE barcode = ? AND returned_at IS NOT NULL
            ORDER BY returned_at DESC
            FETCH FIRST 1 ROWS ONLY""", ITEM_MAPPER, barcode).stream().findFirst();
    }

    public List<RentalItem> findOpenItems(long customerId) {
        return jdbc.query("SELECT " + ITEM_COLUMNS
            + " FROM v_rental_items WHERE customer_id = ? AND returned_at IS NULL ORDER BY due_date",
            ITEM_MAPPER, customerId);
    }

    public List<OverdueItem> findOverdue(Long storeId) {
        String sql = """
            SELECT rental_id, store_id, customer_id, card_no, first_name, last_name, phone_number,
                   barcode, title, format_code, due_date, days_overdue, late_fee_so_far
              FROM v_overdue
            """ + (storeId == null ? "" : " WHERE store_id = ?") + " ORDER BY due_date, last_name";
        Object[] args = storeId == null ? new Object[0] : new Object[] {storeId};
        return jdbc.query(sql,
            (rs, i) -> new OverdueItem(
                rs.getLong("rental_id"),
                rs.getLong("store_id"),
                rs.getLong("customer_id"),
                rs.getString("card_no"),
                rs.getString("first_name") + " " + rs.getString("last_name"),
                rs.getString("phone_number"),
                rs.getString("barcode"),
                rs.getString("title"),
                rs.getString("format_code"),
                rs.getDate("due_date").toLocalDate(),
                rs.getInt("days_overdue"),
                rs.getBigDecimal("late_fee_so_far")),
            args);
    }

    static Rental toRental(long rentalId, List<RentalItem> items) {
        BigDecimal due = items.stream()
            .map(it -> it.fee().add(it.lateFee()))
            .reduce(BigDecimal.ZERO, BigDecimal::add);
        LocalDateTime rentedAt = items.isEmpty() ? null : items.getFirst().rentedAt();
        return new Rental(rentalId, rentedAt, due);
    }

    private static LocalDateTime toLocalDateTime(Timestamp ts) {
        return ts == null ? null : ts.toLocalDateTime();
    }
}
