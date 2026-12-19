package pl.cinerent.reservation;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/** reservation-service: reservations, the waiting queue and cancellation (FR-17 to FR-20). */
@SpringBootApplication(scanBasePackages = "pl.cinerent")
@ConfigurationPropertiesScan("pl.cinerent")
public class ReservationServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(ReservationServiceApplication.class, args);
    }
}
