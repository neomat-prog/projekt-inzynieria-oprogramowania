package pl.cinerent.common.config;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.nio.charset.StandardCharsets;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;
import pl.cinerent.common.security.AppUser.Role;

/**
 * Stateless security of every service: JWT (HS256) issued by auth-service, roles in the "roles"
 * claim (NFR-09, FR-16). CORS is handled only by the API gateway, so the services do not add
 * CORS headers of their own.
 */
@Configuration
public class SecurityConfig {

    /** Value of the "typ" claim of an access token. */
    public static final String ACCESS = "access";
    /** Value of the "typ" claim of a refresh token, accepted only by /api/auth/refresh. */
    public static final String REFRESH = "refresh";
    /** Value of the "typ" claim of the link that confirms the e-mail of a new customer account. */
    public static final String ACTIVATION = "activation";

    @Bean
    public SecurityFilterChain api(HttpSecurity http) throws Exception {
        http.csrf(csrf -> csrf.disable())
            .cors(cors -> cors.disable())
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers(HttpMethod.POST, "/api/auth/login", "/api/auth/refresh").permitAll()
                .requestMatchers("/api/public/**").permitAll()
                .requestMatchers("/actuator/health/**", "/actuator/info", "/actuator/prometheus").permitAll()
                .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                .requestMatchers("/api/platform/**").hasRole(Role.PLATFORM_OPERATOR.name())
                .requestMatchers(HttpMethod.POST, "/api/registrations").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/auth/activate").permitAll()
                .requestMatchers("/api/inventory/**").hasRole(Role.STORE_MANAGER.name())
                .requestMatchers("/api/customers/*/block", "/api/customers/*/unblock").hasRole(Role.STORE_MANAGER.name())
                .requestMatchers("/api/rentals/**", "/api/returns/**", "/api/overdue/**",
                                 "/api/customers/**", "/api/payments/**").hasRole(Role.CLERK.name())
                .anyRequest().authenticated())
            .oauth2ResourceServer(o -> o.jwt(j -> j.jwtAuthenticationConverter(jwtAuthenticationConverter())));
        return http.build();
    }

    @Bean
    public SecretKey jwtKey(CineRentProperties properties) {
        byte[] secret = properties.jwt().secret().getBytes(StandardCharsets.UTF_8);
        if (secret.length < 32) {
            throw new IllegalStateException("cinerent.jwt.secret must have at least 32 bytes");
        }
        return new SecretKeySpec(secret, "HmacSHA256");
    }

    /** Accepts access tokens only: a refresh token is good for /api/auth/refresh and nothing else. */
    @Bean
    public JwtDecoder jwtDecoder(SecretKey jwtKey) {
        return decoder(jwtKey, ACCESS);
    }

    /** Decoder of HS256 tokens of one type ("typ" claim: access or refresh). */
    public static JwtDecoder decoder(SecretKey jwtKey, String type) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(jwtKey).macAlgorithm(MacAlgorithm.HS256).build();
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
            JwtValidators.createDefault(), new JwtClaimValidator<String>("typ", type::equals)));
        return decoder;
    }

    @Bean
    public JwtEncoder jwtEncoder(SecretKey jwtKey) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(jwtKey));
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    private static JwtAuthenticationConverter jwtAuthenticationConverter() {
        var authorities = new JwtGrantedAuthoritiesConverter();
        authorities.setAuthoritiesClaimName("roles");
        authorities.setAuthorityPrefix("ROLE_");
        var converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(authorities);
        return converter;
    }
}
