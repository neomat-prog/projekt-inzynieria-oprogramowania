package pl.cinerent.reservation;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import pl.cinerent.common.db.PlsqlCalls;

/** Writes through PKG_RESERVATION, reads through V_RESERVATION; VPD limits both to one company. */
@Repository
public class ReservationRepository {

    private static final String COLUMNS = """
        reservation_id, customer_id, movie_id, title, store_id, store_name, format_code, barcode,
        status, reserved_at, expires_at""";

    private final JdbcTemplate jdbc;
    private final PlsqlCalls calls;

    public ReservationRepository(JdbcTemplate jdbc, PlsqlCalls calls) {
        this.jdbc = jdbc;
        this.calls = calls;
    }

    /**
     * PKG_RESERVATION.RESERVE takes a free copy with FOR UPDATE SKIP LOCKED: of two customers
     * reserving the last copy at the same moment one gets it (READY), the other waits (PENDING).
     */
    public long reserve(long customerId, long movieId, long storeId, String formatCode) {
        return calls.numberFunction("pkg_reservation.reserve", customerId, movieId, storeId, formatCode).longValue();
    }

    public void cancel(long reservationId) {
        calls.procedure("pkg_reservation.cancel", reservationId);
    }

    public Optional<ReservationView> findById(long reservationId) {
        return jdbc.query("SELECT " + COLUMNS + " FROM v_reservation WHERE reservation_id = ?",
            ReservationRepository::map, reservationId).stream().findFirst();
    }

    public List<ReservationView> findForCustomer(long customerId) {
        return jdbc.query("SELECT " + COLUMNS + " FROM v_reservation WHERE customer_id = ? ORDER BY reserved_at DESC",
            ReservationRepository::map, customerId);
    }

    /** Reservations that still hold a place in the queue or a copy on the shelf. */
    public List<Long> findActiveIds(long customerId) {
        return jdbc.queryForList("""
            SELECT reservation_id FROM v_reservation
             WHERE customer_id = ? AND status IN ('PENDING', 'READY')
             ORDER BY reservation_id""", Long.class, customerId);
    }

    private static ReservationView map(ResultSet rs, int i) throws SQLException {
        return new ReservationView(
            rs.getLong("reservation_id"),
            rs.getLong("customer_id"),
            rs.getLong("movie_id"),
            rs.getString("title"),
            rs.getLong("store_id"),
            rs.getString("store_name"),
            rs.getString("format_code"),
            rs.getString("barcode"),
            rs.getString("status"),
            toLocalDateTime(rs.getTimestamp("reserved_at")),
            toLocalDateTime(rs.getTimestamp("expires_at")));
    }

    private static LocalDateTime toLocalDateTime(Timestamp ts) {
        return ts == null ? null : ts.toLocalDateTime();
    }
}
