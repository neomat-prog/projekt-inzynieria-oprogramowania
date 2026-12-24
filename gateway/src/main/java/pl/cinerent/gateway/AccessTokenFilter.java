package pl.cinerent.gateway;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.crypto.MACVerifier;
import com.nimbusds.jwt.SignedJWT;
import java.nio.charset.StandardCharsets;
import java.text.ParseException;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * Rejects a request without a valid access token before it reaches a service (HS256, signed by
 * auth-service). Each service checks the token again and reads the roles from it; the gateway
 * only stops requests that no service would accept. Login, refresh, account activation,
 * registration and the public catalogue need no token.
 */
@Component
public class AccessTokenFilter implements GlobalFilter, Ordered {

    private static final List<String> PUBLIC = List.of("/api/auth/login", "/api/auth/refresh", "/api/auth/activate",
        "/api/registrations", "/api/public/");

    private final MACVerifier verifier;

    public AccessTokenFilter(@Value("${cinerent.jwt.secret}") String secret) throws JOSEException {
        this.verifier = new MACVerifier(secret.getBytes(StandardCharsets.UTF_8));
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String path = exchange.getRequest().getPath().value();
        if (HttpMethod.OPTIONS.equals(exchange.getRequest().getMethod()) || PUBLIC.stream().anyMatch(path::startsWith)) {
            return chain.filter(exchange);
        }
        String header = exchange.getRequest().getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (header != null && header.startsWith("Bearer ") && isValidAccessToken(header.substring(7))) {
            return chain.filter(exchange);
        }
        exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
        return exchange.getResponse().setComplete();
    }

    boolean isValidAccessToken(String token) {
        try {
            SignedJWT jwt = SignedJWT.parse(token);
            Date expires = jwt.getJWTClaimsSet().getExpirationTime();
            return JWSAlgorithm.HS256.equals(jwt.getHeader().getAlgorithm())
                && jwt.verify(verifier)
                && expires != null && expires.toInstant().isAfter(Instant.now())
                && "access".equals(jwt.getJWTClaimsSet().getStringClaim("typ"));
        } catch (ParseException | JOSEException e) {
            return false;
        }
    }

    /** After the correlation id, so a rejected request is logged with it too. */
    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE + 1;
    }
}
