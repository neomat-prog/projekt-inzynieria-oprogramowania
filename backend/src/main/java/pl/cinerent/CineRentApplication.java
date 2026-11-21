package pl.cinerent;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * CineRent – modular monolith (IP report, section 6). Modules: catalog, customers,
 * rentals, payments, notifications, platform; shared code in common.
 */
@SpringBootApplication
@EnableScheduling
@ConfigurationPropertiesScan
public class CineRentApplication {

    public static void main(String[] args) {
        SpringApplication.run(CineRentApplication.class, args);
    }
}
