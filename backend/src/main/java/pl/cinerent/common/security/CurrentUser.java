package pl.cinerent.common.security;

import java.util.Optional;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;

/** Access to the user of the current request. */
public final class CurrentUser {

    /** Request attribute with the company of a public (not logged-in) catalogue request. */
    public static final String PUBLIC_COMPANY_ATTRIBUTE = "cinerent.publicCompanyId";

    private CurrentUser() {
    }

    public static Optional<AppUser> get() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth instanceof JwtAuthenticationToken token) {
            return Optional.of(AppUser.fromJwt(token.getToken()));
        }
        return Optional.empty();
    }

    public static AppUser require() {
        return get().orElseThrow(() -> new AuthenticationCredentialsNotFoundException("Not logged in"));
    }

    /** Company of the logged-in user or of the public request; null for none (operator). */
    public static Long companyIdOrNull() {
        return get().map(AppUser::companyId).orElseGet(CurrentUser::publicCompanyId);
    }

    public static Long companyId() {
        Long id = companyIdOrNull();
        if (id == null) {
            throw new AuthenticationCredentialsNotFoundException("No company in the request");
        }
        return id;
    }

    private static Long publicCompanyId() {
        RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
        if (attributes == null) {
            return null;
        }
        Object value = attributes.getAttribute(PUBLIC_COMPANY_ATTRIBUTE, RequestAttributes.SCOPE_REQUEST);
        return value instanceof Long id ? id : null;
    }
}
