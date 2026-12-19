package pl.cinerent.reservation;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/**
 * FR-17. customerId is required when a clerk reserves for a customer; a customer reserves for
 * themselves. formatCode null means any format.
 */
public record ReserveRequest(Long customerId,
                             @NotNull Long movieId,
                             @NotNull Long storeId,
                             @Pattern(regexp = "[A-Z]{3}") String formatCode) {
}
