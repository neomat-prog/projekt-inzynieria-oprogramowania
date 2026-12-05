package pl.cinerent.common.security;

import java.time.Instant;

/** Access token (expires at expiresAt) and the refresh token that renews it (NFR-09). */
public record LoginResponse(String token, String refreshToken, Instant expiresAt, AppUser user) {
}
