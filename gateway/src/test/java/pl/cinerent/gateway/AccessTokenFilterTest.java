package pl.cinerent.gateway;

import static org.assertj.core.api.Assertions.assertThat;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import org.junit.jupiter.api.Test;

class AccessTokenFilterTest {

    private static final String SECRET = "test-secret-test-secret-test-secret-1234";

    private final AccessTokenFilter filter = new AccessTokenFilter(SECRET);

    AccessTokenFilterTest() throws Exception {
    }

    @Test
    void acceptsAccessTokenSignedWithTheSecret() throws Exception {
        assertThat(filter.isValidAccessToken(token(SECRET, "access", 60))).isTrue();
    }

    @Test
    void rejectsRefreshTokenExpiredTokenAndOtherSecret() throws Exception {
        assertThat(filter.isValidAccessToken(token(SECRET, "refresh", 60))).isFalse();
        assertThat(filter.isValidAccessToken(token(SECRET, "access", -60))).isFalse();
        assertThat(filter.isValidAccessToken(token("other-secret-other-secret-other-secret-12", "access", 60))).isFalse();
        assertThat(filter.isValidAccessToken("not a token")).isFalse();
    }

    private static String token(String secret, String type, long secondsValid) throws Exception {
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
            .subject("1")
            .claim("typ", type)
            .expirationTime(Date.from(Instant.now().plusSeconds(secondsValid)))
            .build();
        SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), claims);
        jwt.sign(new MACSigner(secret.getBytes(StandardCharsets.UTF_8)));
        return jwt.serialize();
    }
}
