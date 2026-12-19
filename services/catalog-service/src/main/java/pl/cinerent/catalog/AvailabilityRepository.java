package pl.cinerent.catalog;

import java.util.List;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Copies of a movie per store and format (FR-03). The result is cached per company and movie
 * and dropped when rental-service or reservation-service reports a change of that movie.
 */
@Repository
public class AvailabilityRepository {

    static final String CACHE = "availability";

    private final JdbcTemplate jdbc;

    public AvailabilityRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Cacheable(cacheNames = CACHE,
        key = "T(pl.cinerent.common.security.CurrentUser).companyIdOrNull() + ':' + #movieId")
    public List<Availability> of(long movieId) {
        return jdbc.query("""
            SELECT store_id, store_name, format_code, total_copies, available_copies
              FROM v_availability
             WHERE movie_id = ?
             ORDER BY store_name, format_code""",
            (rs, i) -> new Availability(rs.getLong("store_id"), rs.getString("store_name"),
                rs.getString("format_code"), rs.getInt("total_copies"), rs.getInt("available_copies")),
            movieId);
    }

    @CacheEvict(cacheNames = CACHE, key = "#companyId + ':' + #movieId")
    public void evict(long companyId, long movieId) {
    }
}
