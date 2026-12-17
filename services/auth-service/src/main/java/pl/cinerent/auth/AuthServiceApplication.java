package pl.cinerent.auth;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/** auth-service: login, JWT access and refresh tokens, account lock (FR-16, NFR-09). */
@SpringBootApplication(scanBasePackages = "pl.cinerent")
@ConfigurationPropertiesScan("pl.cinerent")
public class AuthServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(AuthServiceApplication.class, args);
    }
}
