package pl.cinerent.auth;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import pl.cinerent.common.security.ActivationTokens;
import pl.cinerent.common.security.AppUser;
import pl.cinerent.common.security.CurrentUser;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    public record RefreshRequest(@NotBlank String refreshToken) {
    }

    public record ActivationRequest(@NotBlank String token) {
    }

    private final LoginService loginService;
    private final JwtService jwtService;
    private final AccountRepository accounts;
    private final ActivationTokens activationTokens;

    public AuthController(LoginService loginService, JwtService jwtService, AccountRepository accounts,
                          ActivationTokens activationTokens) {
        this.loginService = loginService;
        this.jwtService = jwtService;
        this.accounts = accounts;
        this.activationTokens = activationTokens;
    }

    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        return loginService.login(request);
    }

    /** NFR-09: a new access token for the refresh token returned by login. */
    @PostMapping("/refresh")
    public LoginResponse refresh(@Valid @RequestBody RefreshRequest request) {
        return jwtService.refresh(request.refreshToken());
    }

    /** FR-10: the link from the e-mail confirms the address, after that the customer can log in. */
    @PostMapping("/activate")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void activate(@Valid @RequestBody ActivationRequest request) {
        accounts.confirmEmail(activationTokens.accountId(request.token()));
    }

    @GetMapping("/me")
    public AppUser me() {
        return CurrentUser.require();
    }
}
