package employee.managment.auth;

import employee.managment.common.exception.DuplicateFieldException;
import employee.managment.employee.Employee;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.Optional;

@Service
public class UserProvisioningService {

    private final UserAccountRepository userAccountRepository;
    private final PasswordEncoder passwordEncoder;
    private final TemporaryPasswordGenerator passwordGenerator;
    private final SessionManagementService sessionManagementService;

    public UserProvisioningService(
            UserAccountRepository userAccountRepository,
            PasswordEncoder passwordEncoder,
            TemporaryPasswordGenerator passwordGenerator,
            SessionManagementService sessionManagementService) {
        this.userAccountRepository = userAccountRepository;
        this.passwordEncoder = passwordEncoder;
        this.passwordGenerator = passwordGenerator;
        this.sessionManagementService = sessionManagementService;
    }

    @Transactional
    public ProvisionedAccount createAccountForEmployee(Employee employee, Role role) {
        String normalizedEmail = employee.getEmail().trim().toLowerCase(Locale.ROOT);
        Role effectiveRole = role != null ? role : Role.EMPLOYEE;

        if (userAccountRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new DuplicateFieldException("email", "An account with this email already exists");
        }

        String temporaryPassword = passwordGenerator.generate();
        UserAccount user = UserAccount.builder()
                .email(normalizedEmail)
                .passwordHash(passwordEncoder.encode(temporaryPassword))
                .role(effectiveRole)
                .enabled(true)
                .mustChangePassword(true)
                .employee(employee)
                .build();

        UserAccount saved = userAccountRepository.save(user);
        return new ProvisionedAccount(
                saved.getId(),
                saved.getEmail(),
                saved.getRole(),
                temporaryPassword,
                saved.isMustChangePassword()
        );
    }

    @Transactional
    public void syncEmailForEmployee(Long employeeId, String newNormalizedEmail) {
        Optional<UserAccount> accountOpt = userAccountRepository.findByEmployee_EmployeeId(employeeId);
        if (accountOpt.isEmpty()) {
            return;
        }

        UserAccount account = accountOpt.get();
        if (account.getEmail().equalsIgnoreCase(newNormalizedEmail)) {
            return;
        }

        if (userAccountRepository.existsByEmailIgnoreCaseAndIdNot(newNormalizedEmail, account.getId())) {
            throw new DuplicateFieldException("email", "An account with this email already exists");
        }

        String oldEmail = account.getEmail();
        account.setEmail(newNormalizedEmail);
        userAccountRepository.save(account);
        sessionManagementService.expireUserSessions(oldEmail);
    }

    @Transactional
    public void disableAccountForEmployee(Long employeeId) {
        userAccountRepository.findByEmployee_EmployeeId(employeeId).ifPresent(account -> {
            account.setEnabled(false);
            userAccountRepository.save(account);
            sessionManagementService.expireUserSessions(account.getEmail());
        });
    }

    @Transactional(readOnly = true)
    public Optional<AccountSummary> findAccountSummaryByEmployeeId(Long employeeId) {
        return userAccountRepository.findByEmployee_EmployeeId(employeeId)
                .map(user -> new AccountSummary(
                        user.getId(),
                        user.getEmail(),
                        user.getRole(),
                        user.isEnabled(),
                        user.isMustChangePassword()
                ));
    }

    public record ProvisionedAccount(
            Long userId,
            String email,
            Role role,
            String temporaryPassword,
            boolean mustChangePassword
    ) {
    }

    public record AccountSummary(
            Long userId,
            String email,
            Role role,
            boolean enabled,
            boolean mustChangePassword
    ) {
    }
}
