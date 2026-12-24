package pl.cinerent.rental.inventory;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.math.BigDecimal;
import java.time.LocalDate;

/** FR-08: new version of the price list for one format and kind of movie. */
public record NewPriceVersion(@NotNull @Pattern(regexp = "DVD|BLU|UHD") String formatCode,
                              boolean newRelease,
                              @NotNull @FutureOrPresent LocalDate validFrom,
                              @NotNull @DecimalMin("0.00") BigDecimal dailyRate,
                              @NotNull @DecimalMin("0.00") BigDecimal dailyLateFee,
                              @Min(1) @Max(30) int rentalDays) {
}
