package pl.cinerent.rentals;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import oracle.jdbc.OracleConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.SqlOutParameter;
import org.springframework.jdbc.core.SqlParameter;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.simple.SimpleJdbcCall;
import org.springframework.jdbc.core.support.AbstractSqlTypeValue;
import org.springframework.stereotype.Repository;
import pl.cinerent.common.config.CineRentProperties;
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

    private static final String ITEM_COLUMNS = """
        rental_id, customer_id, card_no, first_name, last_name, rented_at, copy_id, barcode,
        copy_status, movie_id, title, format_code, due_date, returned_at, fee, late_fee, days_late""";

    private final JdbcTemplate jdbc;
    private final SimpleJdbcCall checkOutCall;
    private final SimpleJdbcCall checkInCall;
    private final String barcodesType;

    public RentalRepository(JdbcTemplate jdbc, CineRentProperties properties) {
        this.jdbc = jdbc;
        this.barcodesType = properties.db().schema().toUpperCase() + ".T_BARCODES";
        this.checkOutCall = new SimpleJdbcCall(jdbc)
            .withCatalogName("pkg_rental")
            .withFunctionName("check_out")
            .withoutProcedureColumnMetaDataAccess()
            .declareParameters(
                new SqlOutParameter("return", Types.NUMERIC),
                new SqlParameter("p_customer_id", Types.NUMERIC),
                new SqlParameter("p_employee_id", Types.NUMERIC),
                new SqlParameter("p_store_id", Types.NUMERIC),
                new SqlParameter("p_barcodes", Types.ARRAY, barcodesType));
        this.checkInCall = new SimpleJdbcCall(jdbc)
            .withCatalogName("pkg_rental")
            .withFunctionName("check_in")
            .withoutProcedureColumnMetaDataAccess()
            .declareParameters(
                new SqlOutParameter("return", Types.NUMERIC),
                new SqlParameter("p_barcode", Types.VARCHAR),
                new SqlParameter("p_store_id", Types.NUMERIC),
                new SqlParameter("p_damaged", Types.BOOLEAN));
    }

    /** PKG_RENTAL.CHECK_OUT: returns the id of the new rental. */
    public long checkOut(long customerId, long employeeId, long storeId, List<String> barcodes) {
        MapSqlParameterSource params = new MapSqlParameterSource()
            .addValue("p_customer_id", customerId)
            .addValue("p_employee_id", employeeId)
            .addValue("p_store_id", storeId)
            .addValue("p_barcodes", new AbstractSqlTypeValue() {
                @Override
                protected Object createTypeValue(Connection con, int sqlType, String typeName)
                        throws SQLException {
                    return con.unwrap(OracleConnection.class)
                        .createOracleArray(barcodesType, barcodes.toArray(String[]::new));
                }
            });
        BigDecimal rentalId = checkOutCall.executeFunction(BigDecimal.class, params);
        return rentalId.longValue();
    }

    /** PKG_RENTAL.CHECK_IN: returns the late fee. */
    public BigDecimal checkIn(String barcode, long storeId, boolean damaged) {
        MapSqlParameterSource params = new MapSqlParameterSource()
            .addValue("p_barcode", barcode)
            .addValue("p_store_id", storeId)
            .addValue("p_damaged", damaged);
        return checkInCall.executeFunction(BigDecimal.class, params);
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

    static final RowMapper<RentalItem> ITEM_MAPPER = (ResultSet rs, int i) -> new RentalItem(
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
        (Integer) rs.getObject("days_late", Integer.class),
        rs.getLong("customer_id"),
        rs.getString("card_no"),
        rs.getString("first_name") + " " + rs.getString("last_name"));

    static Rental toRental(long rentalId, List<RentalItem> items) {
        BigDecimal due = items.stream()
            .map(it -> it.fee().add(it.lateFee()))
            .reduce(BigDecimal.ZERO, BigDecimal::add);
        LocalDateTime rentedAt = items.isEmpty() ? null : items.get(0).rentedAt();
        return new Rental(rentalId, rentedAt, due);
    }

    private static LocalDateTime toLocalDateTime(Timestamp ts) {
        return ts == null ? null : ts.toLocalDateTime();
    }
}
