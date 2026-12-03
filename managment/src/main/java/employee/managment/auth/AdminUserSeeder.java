package employee.managment.auth;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Component
public class AdminUserSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminUserSeeder.class);
    private static final int MIN_PASSWORD_LENGTH = 8;

    private final UserAccountRepository userAccountRepository;
    private final PasswordEncoder passwordEncoder;
    private final boolean seedEnabled;
    private final String hrEmail;
    private final String hrPassword;

    public AdminUserSeeder(
            UserAccountRepository userAccountRepository,
            PasswordEncoder passwordEncoder,
            @Value("${app.seed.hr.enabled:true}") boolean seedEnabled,
            @Value("${app.seed.hr.email:}") String hrEmail,
            @Value("${app.seed.hr.password:}") String hrPassword) {
        this.userAccountRepository = userAccountRepository;
        this.passwordEncoder = passwordEncoder;
        this.seedEnabled = seedEnabled;
        this.hrEmail = hrEmail;
        this.hrPassword = hrPassword;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!seedEnabled) {
            return;
        }
        boolean credentialsConfigured = hrEmail != null && !hrEmail.isBlank()
                && hrPassword != null && !hrPassword.isBlank();
        if (!credentialsConfigured) {
            if (userAccountRepository.existsByRole(Role.HR)) {
                return;
            }
            throw new IllegalStateException(
                    "No HR account exists and no initial HR credentials are configured. "
                            + "Set DEFAULT_HR_EMAIL and DEFAULT_HR_PASSWORD (at least "
                            + MIN_PASSWORD_LENGTH + " characters), or set SEED_HR_ENABLED=false.");
        }

        String normalizedEmail = hrEmail.trim().toLowerCase(Locale.ROOT);
        if (userAccountRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            return;
        }
        if (hrPassword.length() < MIN_PASSWORD_LENGTH) {
            throw new IllegalStateException(
                    "DEFAULT_HR_PASSWORD must be at least " + MIN_PASSWORD_LENGTH + " characters");
        }

        UserAccount admin = UserAccount.builder()
                .email(normalizedEmail)
                .passwordHash(passwordEncoder.encode(hrPassword))
                .role(Role.HR)
                .enabled(true)
                .mustChangePassword(false)
                .employee(null)
                .build();

        userAccountRepository.save(admin);
        log.info("Seeded default HR administrator account: {}", normalizedEmail);
    }
}
