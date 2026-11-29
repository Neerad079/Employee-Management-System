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

    private final UserAccountRepository userAccountRepository;
    private final PasswordEncoder passwordEncoder;
    private final boolean seedEnabled;
    private final String hrEmail;
    private final String hrPassword;

    public AdminUserSeeder(
            UserAccountRepository userAccountRepository,
            PasswordEncoder passwordEncoder,
            @Value("${app.seed.hr.enabled:true}") boolean seedEnabled,
            @Value("${app.seed.hr.email:hr@company.com}") String hrEmail,
            @Value("${app.seed.hr.password:HrAdmin@123}") String hrPassword) {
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
        String normalizedEmail = hrEmail.trim().toLowerCase(Locale.ROOT);
        if (userAccountRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            return;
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
