package pl.cinerent.customer;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/**
 * FR-10 to FR-12: registration in the portal of one company. Terms and processing of personal
 * data must be accepted; marketing is optional. The password needs 10 characters with a letter
 * and a digit (NFR-09).
 */
public record RegistrationRequest(@NotNull Long companyId,
                                  @NotBlank @Size(max = 50) String firstName,
                                  @NotBlank @Size(max = 80) String lastName,
                                  @NotBlank @Email @Size(max = 120) String email,
                                  @NotNull @Past LocalDate birthDate,
                                  @Pattern(regexp = "\\+?[0-9 ]{9,15}") String phone,
                                  @NotNull @Size(min = 10, max = 72)
                                  @Pattern(regexp = "^(?=.*\\p{L})(?=.*\\d).*$",
                                           message = "must contain a letter and a digit") String password,
                                  boolean marketing,
                                  @AssertTrue boolean termsAccepted,
                                  @AssertTrue boolean privacyAccepted) {
}
