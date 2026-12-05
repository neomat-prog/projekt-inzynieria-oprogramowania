package pl.cinerent.common.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Application settings (prefix "cinerent" in application.yml). */
@ConfigurationProperties(prefix = "cinerent")
public record CineRentProperties(Jwt jwt, Notifications notifications) {

    /** HS256 secret (at least 32 bytes), access token and refresh token lifetimes. */
    public record Jwt(String secret, Duration ttl, Duration refreshTtl) {
    }

    public record Notifications(String from) {
    }
}
