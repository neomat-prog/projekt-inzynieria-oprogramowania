package pl.cinerent.common.security;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** companyId is needed only when the same e-mail exists in several companies. */
public record LoginRequest(@NotBlank @Email @Size(max = 120) String login,
                           @NotBlank @Size(max = 100) String password,
                           Long companyId) {
}
