package pl.cinerent.rental.inventory;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.math.BigDecimal;

/** FR-07: a purchased copy put on the shelf of a store. */
public record NewCopy(@NotNull @Pattern(regexp = "[A-Z]{3}[0-9]{5}") String barcode,
                      @NotNull Long movieId,
                      @NotNull Long storeId,
                      @NotNull @Pattern(regexp = "DVD|BLU|UHD") String formatCode,
                      @DecimalMin("0.00") BigDecimal purchasePrice) {
}
