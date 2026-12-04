package pl.cinerent.common.security;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import pl.cinerent.common.config.CineRentProperties;
import pl.cinerent.common.security.AppUser.Role;

/** Issues JWT tokens for logged-in users. */
@Service
public class JwtService {

    public record IssuedToken(String token, Instant expiresAt) {
    }

    private final JwtEncoder encoder;
    private final CineRentProperties properties;

    public JwtService(JwtEncoder encoder, CineRentProperties properties) {
        this.encoder = encoder;
        this.properties = properties;
    }

    public IssuedToken issue(AppUser user) {
        Instant now = Instant.now();
        Instant expires = now.plus(properties.jwt().ttl());
        Map<String, Object> claims = new HashMap<>();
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
        return new IssuedToken(encoder.encode(JwtEncoderParameters.from(header, set)).getTokenValue(), expires);
    }
}
