package pl.cinerent.common.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Application settings (prefix "cinerent" in application.yml). */
@ConfigurationProperties(prefix = "cinerent")
public record CineRentProperties(Db db, Jwt jwt, Notifications notifications) {

    /** Schema that owns the database objects, e.g. CINERENT. */
    public record Db(String schema) {
    }

    /** HS256 secret (at least 32 bytes) and token lifetime. */
    public record Jwt(String secret, Duration ttl) {
    }

    public record Notifications(boolean enabled, String from) {
    }
}
