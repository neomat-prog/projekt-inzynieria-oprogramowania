package pl.cinerent.auth;

import java.time.Instant;
import pl.cinerent.common.security.AppUser;

/** Access token (expires at expiresAt) and the refresh token that renews it (NFR-09). */
public record LoginResponse(String token, String refreshToken, Instant expiresAt, AppUser user) {
}
