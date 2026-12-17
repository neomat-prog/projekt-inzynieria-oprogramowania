package pl.cinerent.rental;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import pl.cinerent.rental.model.PaymentMethod;

/**
 * UC-02: copies scanned for a customer.
 *
 * @param paymentMethod how the rental fee was paid at the counter, null if not paid yet
 */
public record CheckOutRequest(@NotNull Long customerId,
                              @NotEmpty @Size(max = 20) List<@NotBlank @Size(max = 20) String> barcodes,
                              PaymentMethod paymentMethod) {
}
