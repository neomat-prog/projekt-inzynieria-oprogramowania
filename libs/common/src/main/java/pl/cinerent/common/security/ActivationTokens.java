package pl.cinerent.common.security;

import java.time.Duration;
import java.time.Instant;
import javax.crypto.SecretKey;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.stereotype.Component;
import pl.cinerent.common.config.SecurityConfig;
import pl.cinerent.common.db.DomainException;
import pl.cinerent.common.db.ErrorCode;

/**
 * Link that confirms the e-mail of an account created in the portal (FR-10). customer-service
 * signs it when the customer registers, auth-service checks it. The token is valid for 48 hours
 * and is good for nothing else, because its "typ" claim is "activation".
 */
@Component
public class ActivationTokens {

    static final Duration VALIDITY = Duration.ofHours(48);

    private final JwtEncoder encoder;
    private final JwtDecoder decoder;

    public ActivationTokens(JwtEncoder encoder, SecretKey jwtKey) {
        this.encoder = encoder;
        this.decoder = SecurityConfig.decoder(jwtKey, SecurityConfig.ACTIVATION);
    }

    public String issue(long accountId) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
            .issuer("cinerent")
            .subject(Long.toString(accountId))
            .issuedAt(now)
            .expiresAt(now.plus(VALIDITY))
            .claim("typ", SecurityConfig.ACTIVATION)
            .build();
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
            .getTokenValue();
    }

    /** Account id from a valid token; an expired or forged link is rejected. */
    public long accountId(String token) {
        try {
            return Long.parseLong(decoder.decode(token).getSubject());
        } catch (JwtException | NumberFormatException e) {
            throw new DomainException(ErrorCode.VALIDATION, "The activation link is invalid or has expired");
        }
    }
}
