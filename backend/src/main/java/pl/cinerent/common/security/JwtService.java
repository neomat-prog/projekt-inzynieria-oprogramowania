package pl.cinerent.common.security;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import javax.crypto.SecretKey;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.stereotype.Service;
import pl.cinerent.common.config.CineRentProperties;
import pl.cinerent.common.config.SecurityConfig;
import pl.cinerent.common.db.DomainException;
import pl.cinerent.common.db.ErrorCode;
import pl.cinerent.common.security.AppUser.Role;

/** NFR-09: short-lived access tokens and a refresh token that renews them. */
@Service
public class JwtService {

    public static final String ACCESS = "access";
    public static final String REFRESH = "refresh";

    private final JwtEncoder encoder;
    private final JwtDecoder refreshDecoder;
    private final CineRentProperties properties;

    public JwtService(JwtEncoder encoder, SecretKey jwtKey, CineRentProperties properties) {
        this.encoder = encoder;
        this.refreshDecoder = SecurityConfig.decoder(jwtKey, REFRESH);
        this.properties = properties;
    }

    public LoginResponse issue(AppUser user) {
        Instant now = Instant.now();
        String refreshToken = encode(user, REFRESH, now, now.plus(properties.jwt().refreshTtl()));
        return access(user, refreshToken, now);
    }

    /**
     * A new access token with the claims of the refresh token; the refresh token keeps its expiry,
     * so the user logs in again when it ends.
     * ponytail: stateless, a locked account keeps working until its refresh token expires;
     * check the account in the database here if that window is too long.
     */
    public LoginResponse refresh(String refreshToken) {
        try {
            return access(AppUser.fromJwt(refreshDecoder.decode(refreshToken)), refreshToken, Instant.now());
        } catch (JwtException e) {
            throw new DomainException(ErrorCode.INVALID_CREDENTIALS, "Invalid or expired refresh token");
        }
    }

    private LoginResponse access(AppUser user, String refreshToken, Instant now) {
        Instant expires = now.plus(properties.jwt().ttl());
        return new LoginResponse(encode(user, ACCESS, now, expires), refreshToken, expires, user);
    }

    private String encode(AppUser user, String type, Instant now, Instant expires) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("typ", type);
        claims.put("role", user.role().name());
        claims.put("roles", user.roles().stream().map(Role::name).toList());
        claims.put("name", user.displayName());
        claims.put("companyId", user.companyId());
        claims.put("companyName", user.companyName());
        claims.put("employeeId", user.employeeId());
        claims.put("storeId", user.storeId());
        claims.put("storeName", user.storeName());
        claims.put("customerId", user.customerId());
        claims.values().removeIf(Objects::isNull);   // a JWT claim cannot be null

        JwtClaimsSet set = JwtClaimsSet.builder()
            .issuer("cinerent")
            .subject(Long.toString(user.accountId()))
            .issuedAt(now)
            .expiresAt(expires)
            .claims(c -> c.putAll(claims))
            .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return encoder.encode(JwtEncoderParameters.from(header, set)).getTokenValue();
    }
}
