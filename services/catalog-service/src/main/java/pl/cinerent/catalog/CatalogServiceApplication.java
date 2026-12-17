package pl.cinerent.catalog;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.cache.annotation.EnableCaching;

/** catalog-service: catalogue of movies, Oracle Text search, availability in stores (FR-01 to FR-03). */
@SpringBootApplication(scanBasePackages = "pl.cinerent")
@ConfigurationPropertiesScan("pl.cinerent")
@EnableCaching
public class CatalogServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(CatalogServiceApplication.class, args);
    }
}
