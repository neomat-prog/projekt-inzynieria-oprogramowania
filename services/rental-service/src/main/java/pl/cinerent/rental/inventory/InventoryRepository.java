package pl.cinerent.rental.inventory;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import pl.cinerent.common.db.PlsqlCalls;

/** FR-06 to FR-08: copies and price list through PKG_INVENTORY, reads through views limited by VPD. */
@Repository
public class InventoryRepository {

    public record PriceVersion(long priceListId, String formatCode, boolean newRelease, LocalDate validFrom,
                               LocalDate validTo, BigDecimal dailyRate, BigDecimal dailyLateFee, int rentalDays) {
    }

    public record Copy(long copyId, String barcode, long movieId, String title, long storeId, String storeName,
                       String formatCode, String status) {
    }

    public record Store(long storeId, String name, String city) {
    }

    private final JdbcTemplate jdbc;
    private final PlsqlCalls calls;

    public InventoryRepository(JdbcTemplate jdbc, PlsqlCalls calls) {
        this.jdbc = jdbc;
        this.calls = calls;
    }

    public List<PriceVersion> priceList() {
        return jdbc.query("""
            SELECT price_list_id, format_code, is_new_release, valid_from, valid_to,
                   daily_rate, daily_late_fee, rental_days
              FROM v_price_list
             ORDER BY format_code, is_new_release, valid_from DESC""",
            (rs, i) -> new PriceVersion(
                rs.getLong("price_list_id"),
                rs.getString("format_code"),
                "Y".equals(rs.getString("is_new_release")),
                rs.getDate("valid_from").toLocalDate(),
                rs.getDate("valid_to") == null ? null : rs.getDate("valid_to").toLocalDate(),
                rs.getBigDecimal("daily_rate"),
                rs.getBigDecimal("daily_late_fee"),
                rs.getInt("rental_days")));
    }

    /** RB-10: a new version from a date; the old ones stay as history. */
    public long addPriceVersion(NewPriceVersion v) {
        return calls.numberFunction("pkg_inventory.add_price_version", v.formatCode(), v.newRelease() ? "Y" : "N",
            Date.valueOf(v.validFrom()), v.dailyRate(), v.dailyLateFee(), v.rentalDays()).longValue();
    }

    public List<Copy> copies(Long storeId, String query) {
        String like = query == null || query.isBlank() ? null : "%" + query.strip().toUpperCase() + "%";
        return jdbc.query("""
            SELECT copy_id, barcode, movie_id, title, store_id, store_name, format_code, status
              FROM v_media_copy
             WHERE (? IS NULL OR store_id = ?)
               AND (? IS NULL OR UPPER(title) LIKE ? OR barcode LIKE ?)
             ORDER BY store_name, title, barcode
             FETCH FIRST 200 ROWS ONLY""",
            (rs, i) -> new Copy(rs.getLong("copy_id"), rs.getString("barcode"), rs.getLong("movie_id"),
                rs.getString("title"), rs.getLong("store_id"), rs.getString("store_name"),
                rs.getString("format_code"), rs.getString("status")),
            storeId, storeId, like, like, like);
    }

    public Optional<Copy> copyByBarcode(String barcode) {
        return jdbc.query("""
            SELECT copy_id, barcode, movie_id, title, store_id, store_name, format_code, status
              FROM v_media_copy WHERE barcode = ?""",
            (rs, i) -> new Copy(rs.getLong("copy_id"), rs.getString("barcode"), rs.getLong("movie_id"),
                rs.getString("title"), rs.getLong("store_id"), rs.getString("store_name"),
                rs.getString("format_code"), rs.getString("status")),
            barcode.strip().toUpperCase()).stream().findFirst();
    }

    public long addCopy(NewCopy c) {
        return calls.numberFunction("pkg_inventory.add_copy", c.barcode(), c.movieId(), c.storeId(), c.formatCode(),
            c.purchasePrice()).longValue();
    }

    public void moveCopy(long copyId, long storeId) {
        calls.procedure("pkg_inventory.move_copy", copyId, storeId);
    }

    public List<Store> stores() {
        return jdbc.query("SELECT store_id, name, city FROM v_store ORDER BY name",
            (rs, i) -> new Store(rs.getLong("store_id"), rs.getString("name"), rs.getString("city")));
    }
}
