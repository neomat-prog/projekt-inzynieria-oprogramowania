package pl.cinerent.rentals;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** UC-03: a returned copy and the assessment of the disc. */
public record CheckInRequest(@NotBlank @Size(max = 20) String barcode, boolean damaged) {
}
