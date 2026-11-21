package pl.cinerent.common.security;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import pl.cinerent.common.config.CineRentProperties;

/** Issues JWT tokens for logged-in users. */
@Service
public class JwtService {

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
        putIfNotNull(claims, "companyId", user.companyId());
        putIfNotNull(claims, "companyName", user.companyName());
        putIfNotNull(claims, "accountType", user.accountType());
        putIfNotNull(claims, "role", user.role());
        putIfNotNull(claims, "employeeId", user.employeeId());
        putIfNotNull(claims, "storeId", user.storeId());
        putIfNotNull(claims, "storeName", user.storeName());
        putIfNotNull(claims, "customerId", user.customerId());
        putIfNotNull(claims, "name", user.displayName());
        claims.put("roles", user.roles());

        JwtClaimsSet set = JwtClaimsSet.builder()
            .issuer("cinerent")
            .subject(Long.toString(user.accountId()))
            .issuedAt(now)
            .expiresAt(expires)
            .claims(c -> c.putAll(claims))
            .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        String token = encoder.encode(JwtEncoderParameters.from(header, set)).getTokenValue();
        return new IssuedToken(token, expires);
    }

    private static void putIfNotNull(Map<String, Object> claims, String name, Object value) {
        if (value != null) {
            claims.put(name, value);
        }
    }

    public record IssuedToken(String token, Instant expiresAt) {
    }
}
