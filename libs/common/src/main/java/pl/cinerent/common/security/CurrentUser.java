package pl.cinerent.common.security;

import java.util.Optional;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import pl.cinerent.common.db.CompanyContext;

/** Access to the user of the current request. */
public final class CurrentUser {

    /** Request attribute with the company of a public (not logged-in) catalogue request. */
    public static final String PUBLIC_COMPANY_ATTRIBUTE = "cinerent.publicCompanyId";

    private CurrentUser() {
    }

    public static Optional<AppUser> get() {
        return SecurityContextHolder.getContext().getAuthentication() instanceof JwtAuthenticationToken token
            ? Optional.of(AppUser.fromJwt(token.getToken()))
            : Optional.empty();
    }

    public static AppUser require() {
        return get().orElseThrow(() -> new AuthenticationCredentialsNotFoundException("Not logged in"));
    }

    /**
     * Company set explicitly by {@link CompanyContext} (event listeners), otherwise the company of
     * the logged-in user or of the public request; null for none (platform operator).
     */
    public static Long companyIdOrNull() {
        Long explicit = CompanyContext.current();
        if (explicit != null) {
            return explicit;
        }
        return get().map(AppUser::companyId).orElseGet(CurrentUser::publicCompanyId);
    }

    private static Long publicCompanyId() {
        return RequestContextHolder.getRequestAttributes() instanceof RequestAttributes attributes
                && attributes.getAttribute(PUBLIC_COMPANY_ATTRIBUTE, RequestAttributes.SCOPE_REQUEST) instanceof Long id
            ? id : null;
    }
}
