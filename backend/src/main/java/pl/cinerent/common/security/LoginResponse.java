package pl.cinerent.common.security;

import java.time.Instant;

public record LoginResponse(String token, Instant expiresAt, AppUser user) {
}
