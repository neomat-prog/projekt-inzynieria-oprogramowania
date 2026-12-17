package pl.cinerent.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * API gateway: the frontend talks only to it. It routes /api/** to the services by path and
 * answers CORS. The JWT token is passed on unchanged and checked by every service itself.
 */
@SpringBootApplication
public class GatewayApplication {

    public static void main(String[] args) {
        SpringApplication.run(GatewayApplication.class, args);
    }
}
