package pl.cinerent.payment;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/** payment-service: payments of late fees (FR-25). */
@SpringBootApplication(scanBasePackages = "pl.cinerent")
@ConfigurationPropertiesScan("pl.cinerent")
public class PaymentServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(PaymentServiceApplication.class, args);
    }
}
