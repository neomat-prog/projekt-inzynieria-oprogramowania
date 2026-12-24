package pl.cinerent.customer;

import java.sql.Date;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import pl.cinerent.common.db.CompanyContext;
import pl.cinerent.common.db.PlsqlCalls;
import pl.cinerent.common.events.DomainEvent;
import pl.cinerent.common.events.EventPublisher;
import pl.cinerent.common.events.EventTypes;
import pl.cinerent.common.events.Topics;
import pl.cinerent.common.security.ActivationTokens;

/**
 * Process P1 from the portal. In one transaction PKG_CUSTOMER saves the customer with the
 * consents, PKG_ACCOUNT the account (not confirmed yet) and PKG_NOTIFICATION the e-mail with
 * the activation link. notification-service sends it when CustomerRegistered arrives.
 */
@Service
public class RegistrationService {

    public record Registered(long customerId, String cardNo) {
    }

    private final PlsqlCalls calls;
    private final CustomerRepository customers;
    private final PasswordEncoder passwords;
    private final ActivationTokens tokens;
    private final EventPublisher events;
    private final String portalUrl;
    private final TransactionTemplate transaction;

    public RegistrationService(PlsqlCalls calls, CustomerRepository customers, PasswordEncoder passwords,
                               ActivationTokens tokens, EventPublisher events, TransactionTemplate transaction,
                               @Value("${cinerent.portal-url:http://localhost:8081}") String portalUrl) {
        this.calls = calls;
        this.customers = customers;
        this.passwords = passwords;
        this.tokens = tokens;
        this.events = events;
        this.transaction = transaction;
        this.portalUrl = portalUrl;
    }

    /**
     * The request comes without a token, so the company of the portal becomes the VPD context.
     * The transaction starts inside it, because the context is set when the connection is taken.
     */
    public Registered register(RegistrationRequest r) {
        return CompanyContext.callAs(r.companyId(), () -> transaction.execute(status -> registerInCompany(r)));
    }

    private Registered registerInCompany(RegistrationRequest r) {
        long customerId = calls.numberFunction("pkg_customer.add_customer",
            r.firstName().strip(), r.lastName().strip(), r.email(), Date.valueOf(r.birthDate()),
            null, null, null, r.phone(), "MOBILE", r.marketing() ? "Y" : "N", "PORTAL", r.companyId()).longValue();
        long accountId = calls.numberFunction("pkg_account.create_account",
            r.email(), passwords.encode(r.password()), "CUSTOMER", customerId, null, r.companyId(), "N").longValue();

        String link = portalUrl + "/activate?token=" + tokens.issue(accountId);
        calls.procedure("pkg_notification.enqueue", customerId, "ACCOUNT_ACTIVATION",
            "Potwierdź konto w wypożyczalni",
            "Dzień dobry " + r.firstName().strip() + ",\n\n"
                + "dziękujemy za rejestrację. Kliknij w link, aby potwierdzić adres e-mail i aktywować konto:\n"
                + link + "\n\nLink jest ważny 48 godzin.");

        String cardNo = customers.findById(customerId).orElseThrow().cardNo();
        events.publish(Topics.CUSTOMER, Long.toString(customerId), DomainEvent.of(EventTypes.CUSTOMER_REGISTERED,
            r.companyId(), Map.of("customerId", customerId, "accountId", accountId, "source", "PORTAL")));
        return new Registered(customerId, cardNo);
    }
}
