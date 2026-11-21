package pl.cinerent.common.security;

import java.util.List;
import java.util.Map;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.cinerent.common.db.DomainException;
import pl.cinerent.common.db.ErrorCode;
import pl.cinerent.common.security.AccountRepository.AccountRow;
import pl.cinerent.common.security.AccountRepository.EmployeeRow;

/** FR-16: login with e-mail and password, lock after 5 failed attempts. */
@Service
public class LoginService {

    private final AccountRepository accounts;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public LoginService(AccountRepository accounts, PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.accounts = accounts;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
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
            // the same e-mail in several companies: the user chooses the company
            List<Map<String, Object>> companies = candidates.stream()
                .map(a -> Map.<String, Object>of("companyId", a.companyId(), "companyName", a.companyName()))
                .toList();
            throw new DomainException(ErrorCode.AMBIGUOUS_LOGIN, "Choose the company",
                null, Map.of("companies", companies));
        }
        AccountRow account = candidates.get(0);
        if (account.locked()) {
            throw new DomainException(ErrorCode.ACCOUNT_LOCKED, "Account locked until " + account.lockedUntil());
        }
        if (!passwordEncoder.matches(request.password(), account.passwordHash())) {
            accounts.registerLoginAttempt(account.accountId(), false);
            throw new DomainException(ErrorCode.INVALID_CREDENTIALS, "Invalid login or password");
        }
        if (AppUser.CUSTOMER.equals(account.accountType()) && !account.emailConfirmed()) {
            throw new DomainException(ErrorCode.ACCOUNT_NOT_CONFIRMED, "Account not activated");
        }
        accounts.registerLoginAttempt(account.accountId(), true);

        AppUser user = switch (account.accountType()) {
            case "EMPLOYEE" -> employee(account, request.login());
            case "CUSTOMER" -> new AppUser(account.accountId(), account.companyId(), account.companyName(),
                account.accountType(), AppUser.CUSTOMER, null, null, null, account.customerId(),
                request.login());
            default -> new AppUser(account.accountId(), null, null, account.accountType(),
                AppUser.OPERATOR, null, null, null, null, "Operator platformy");
        };
        JwtService.IssuedToken token = jwtService.issue(user);
        return new LoginResponse(token.token(), token.expiresAt(), user);
    }

    private AppUser employee(AccountRow account, String login) {
        // EMPLOYEE is protected by VPD: the company context is needed to read the row
        accounts.setCompanyContext(account.companyId());
        EmployeeRow e = accounts.employeeDetails(account.employeeId())
            .orElseThrow(() -> new DomainException(ErrorCode.ACCOUNT_DISABLED, "Employee not found"));
        if (e.terminated()) {
            throw new DomainException(ErrorCode.ACCOUNT_DISABLED, "Employee no longer works in the company");
        }
        return new AppUser(account.accountId(), account.companyId(), account.companyName(),
            account.accountType(), e.role(), e.employeeId(), e.storeId(), e.storeName(), null,
            e.firstName() + " " + e.lastName());
    }
}
