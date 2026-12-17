package pl.cinerent.auth;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pl.cinerent.common.security.AppUser;
import pl.cinerent.common.security.CurrentUser;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    public record RefreshRequest(@NotBlank String refreshToken) {
    }

    private final LoginService loginService;
    private final JwtService jwtService;

    public AuthController(LoginService loginService, JwtService jwtService) {
        this.loginService = loginService;
        this.jwtService = jwtService;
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

    @GetMapping("/me")
    public AppUser me() {
        return CurrentUser.require();
    }
}
