package pl.cinerent.rental;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/** rental-service: check-out, check-in and overdue items at the counter (FR-21 to FR-26). */
@SpringBootApplication(scanBasePackages = "pl.cinerent")
@ConfigurationPropertiesScan("pl.cinerent")
public class RentalServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(RentalServiceApplication.class, args);
    }
}
