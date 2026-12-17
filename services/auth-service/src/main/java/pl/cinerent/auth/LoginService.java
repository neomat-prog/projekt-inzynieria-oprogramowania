package pl.cinerent.auth;

import java.util.List;
import java.util.Map;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.cinerent.common.db.DomainException;
import pl.cinerent.common.db.ErrorCode;
import pl.cinerent.auth.AccountRepository.AccountRow;
import pl.cinerent.auth.AccountRepository.AccountType;
import pl.cinerent.common.events.DomainEvent;
import pl.cinerent.common.events.EventPublisher;
import pl.cinerent.common.events.EventTypes;
import pl.cinerent.common.events.Topics;
import pl.cinerent.common.security.AppUser;
import pl.cinerent.common.security.AppUser.Role;

/** FR-16: login with e-mail and password, lock after 5 failed attempts. */
@Service
public class LoginService {

    /** A company to choose when the same e-mail has accounts in several companies. */
    public record CompanyChoice(Long companyId, String companyName) {
    }

    private final AccountRepository accounts;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final EventPublisher events;

    public LoginService(AccountRepository accounts, PasswordEncoder passwordEncoder, JwtService jwtService,
                        EventPublisher events) {
        this.accounts = accounts;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.events = events;
    }

    /** The failed attempt is counted even though the login ends with an exception. */
    @Transactional(noRollbackFor = DomainException.class)
    public LoginResponse login(LoginRequest request) {
        List<AccountRow> candidates = accounts.findForLogin(request.login()).stream()
            .filter(a -> request.companyId() == null || request.companyId().equals(a.companyId()))
            .toList();
        if (candidates.isEmpty()) {
            throw new DomainException(ErrorCode.INVALID_CREDENTIALS, "Invalid login or password");
        }
        if (candidates.size() > 1) {
            var companies = candidates.stream().map(a -> new CompanyChoice(a.companyId(), a.companyName())).toList();
            throw new DomainException(ErrorCode.AMBIGUOUS_LOGIN, "Choose the company", Map.of("companies", companies));
        }
        AccountRow account = candidates.getFirst();
        if (account.locked()) {
            throw new DomainException(ErrorCode.ACCOUNT_LOCKED, "Account locked until " + account.lockedUntil());
        }
        if (!passwordEncoder.matches(request.password(), account.passwordHash())) {
            accounts.registerLoginAttempt(account.accountId(), false);
            events.publish(Topics.ACCOUNT, Long.toString(account.accountId()),
                DomainEvent.of(EventTypes.LOGIN_FAILED, account.companyId(), Map.of("accountId", account.accountId())));
            throw new DomainException(ErrorCode.INVALID_CREDENTIALS, "Invalid login or password");
        }
        if (account.type() == AccountType.CUSTOMER && !account.emailConfirmed()) {
            throw new DomainException(ErrorCode.ACCOUNT_NOT_CONFIRMED, "Account not activated");
        }
        accounts.registerLoginAttempt(account.accountId(), true);

        AppUser user = switch (account.type()) {
            case EMPLOYEE -> employee(account);
            case CUSTOMER -> new AppUser(account.accountId(), account.companyId(), account.companyName(),
                Role.CUSTOMER, null, null, null, account.customerId(), request.login());
            case OPERATOR -> new AppUser(account.accountId(), null, null,
                Role.PLATFORM_OPERATOR, null, null, null, null, "Operator platformy");
        };
        return jwtService.issue(user);
    }

    private AppUser employee(AccountRow account) {
        accounts.setCompanyContext(account.companyId());
        var e = accounts.employeeDetails(account.employeeId())
            .orElseThrow(() -> new DomainException(ErrorCode.ACCOUNT_DISABLED, "Employee not found"));
        if (e.terminated()) {
            throw new DomainException(ErrorCode.ACCOUNT_DISABLED, "Employee no longer works in the company");
        }
        return new AppUser(account.accountId(), account.companyId(), account.companyName(),
            Role.valueOf(e.role()), e.employeeId(), e.storeId(), e.storeName(), null,
            e.firstName() + " " + e.lastName());
    }
}
