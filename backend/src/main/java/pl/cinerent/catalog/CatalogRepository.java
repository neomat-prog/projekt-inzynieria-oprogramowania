package pl.cinerent.catalog;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Catalogue shared by all companies; availability comes from V_AVAILABILITY and is
 * limited by VPD to the company of the request. Title search uses Oracle Text (NFR-01).
 */
@Repository
public class CatalogRepository {

    private static final String SUMMARY = """
        SELECT m.movie_id, m.title, m.original_title, m.release_year, m.runtime_min,
               m.age_rating, m.is_new_release,
               (SELECT LISTAGG(g.name, ', ') WITHIN GROUP (ORDER BY g.name)
                  FROM movie_genre mg JOIN genre g ON g.genre_id = mg.genre_id
                 WHERE mg.movie_id = m.movie_id) AS genres,
               (SELECT LISTAGG(p.first_name || ' ' || p.last_name, ', ') WITHIN GROUP (ORDER BY p.last_name)
                  FROM movie_person mp JOIN person p ON p.person_id = mp.person_id
                 WHERE mp.movie_id = m.movie_id AND mp.role = 'DIRECTOR') AS directors,
               (SELECT NVL(SUM(a.available_copies), 0)
                  FROM v_availability a
                 WHERE a.movie_id = m.movie_id
                   AND (a.store_id = :store OR :store IS NULL)
                   AND (a.format_code = :format OR :format IS NULL)) AS available_copies
          FROM movie m
        """;

    private final JdbcTemplate jdbc;

    public CatalogRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<MovieSummary> search(CatalogSearch s) {
        List<String> where = new ArrayList<>();
        List<Object> args = new ArrayList<>();
        String text = textQuery(s.q());
        if (text != null) {
            where.add("(CONTAINS(m.title, ?) > 0 OR EXISTS (SELECT 1 FROM movie_person mp"
                + " JOIN person p ON p.person_id = mp.person_id"
                + " WHERE mp.movie_id = m.movie_id AND UPPER(p.last_name) LIKE UPPER(?) || '%'))");
            args.add(text);
            args.add(s.q().trim());
        }
        if (s.genreId() != null) {
            // the genre or any of its subgenres (hierarchy, RB-13)
            where.add("EXISTS (SELECT 1 FROM movie_genre mg WHERE mg.movie_id = m.movie_id AND mg.genre_id IN"
                + " (SELECT genre_id FROM genre START WITH genre_id = ? CONNECT BY PRIOR genre_id = parent_genre_id))");
            args.add(s.genreId());
        }
        String sql = "SELECT * FROM (" + bindStoreAndFormat(SUMMARY, s)
            + (where.isEmpty() ? "" : " WHERE " + String.join(" AND ", where)) + ")"
            + (s.availableOnly() ? " WHERE available_copies > 0" : "")
            + " ORDER BY title FETCH FIRST 100 ROWS ONLY";
        return jdbc.query(sql, CatalogRepository::mapSummary, args.toArray());
    }

    public Optional<MovieDetails> findDetails(long movieId) {
        List<MovieSummary> movie = jdbc.query(bindStoreAndFormat(SUMMARY, new CatalogSearch(null, null, null, null, false))
            + " WHERE m.movie_id = ?", CatalogRepository::mapSummary, movieId);
        if (movie.isEmpty()) {
            return Optional.empty();
        }
        String description = jdbc.queryForObject(
            "SELECT DBMS_LOB.SUBSTR(description, 4000, 1) FROM movie WHERE movie_id = ?", String.class, movieId);
        List<Credit> credits = jdbc.query("""
            SELECT p.first_name || ' ' || p.last_name AS name, mp.role, mp.character_name
              FROM movie_person mp JOIN person p ON p.person_id = mp.person_id
             WHERE mp.movie_id = ?
             ORDER BY DECODE(mp.role, 'DIRECTOR', 1, 'WRITER', 2, 3), p.last_name""",
            (rs, i) -> new Credit(rs.getString("name"), rs.getString("role"), rs.getString("character_name")),
            movieId);
        List<Availability> availability = jdbc.query("""
            SELECT store_id, store_name, format_code, total_copies, available_copies
              FROM v_availability
             WHERE movie_id = ?
             ORDER BY store_name, format_code""",
            (rs, i) -> new Availability(rs.getLong("store_id"), rs.getString("store_name"),
                rs.getString("format_code"), rs.getInt("total_copies"), rs.getInt("available_copies")),
            movieId);
        return Optional.of(new MovieDetails(movie.get(0), description, credits, availability));
    }

    public List<Genre> genres() {
        return jdbc.query("SELECT genre_id, name, parent_genre_id FROM genre ORDER BY name",
            (rs, i) -> new Genre(rs.getLong("genre_id"), rs.getString("name"),
                (Long) rs.getObject("parent_genre_id", Long.class)));
    }

    public List<Store> stores() {
        return jdbc.query("SELECT store_id, name, street, postal_code, city FROM v_store ORDER BY name",
            (rs, i) -> new Store(rs.getLong("store_id"), rs.getString("name"), rs.getString("street"),
                rs.getString("postal_code"), rs.getString("city")));
    }

    /**
     * Oracle Text query from user input: words of at least 2 letters or digits, each with
     * a trailing wildcard, joined with AND ("dun cz" -> "dun% AND cz%"). Null for no words.
     */
    static String textQuery(String q) {
        if (q == null) {
            return null;
        }
        String joined = Arrays.stream(q.split("[^\\p{L}\\p{N}]+"))
            .filter(w -> w.length() >= 2)
            .limit(5)
            .map(w -> w.toLowerCase() + "%")
            .collect(Collectors.joining(" AND "));
        return joined.isEmpty() ? null : joined;
    }

    /** Store and format filters are literals of validated types (numbers, 3-letter codes). */
    private static String bindStoreAndFormat(String sql, CatalogSearch s) {
        String store = s.storeId() == null ? "NULL" : Long.toString(s.storeId());
        String format = s.formatCode() == null || !s.formatCode().matches("[A-Z]{3}")
            ? "NULL" : "'" + s.formatCode() + "'";
        return sql.replace(":store", store).replace(":format", format);
    }

    private static MovieSummary mapSummary(ResultSet rs, int i) throws SQLException {
        return new MovieSummary(
            rs.getLong("movie_id"),
            rs.getString("title"),
            rs.getString("original_title"),
            rs.getInt("release_year"),
            rs.getInt("runtime_min"),
            rs.getString("age_rating"),
            "Y".equals(rs.getString("is_new_release")),
            rs.getString("genres"),
            rs.getString("directors"),
            rs.getInt("available_copies"));
    }
}
