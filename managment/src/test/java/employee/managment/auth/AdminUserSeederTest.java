package employee.managment.auth;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminUserSeederTest {

    @Mock
    private UserAccountRepository userAccountRepository;

    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    @Test
    void seedsDefaultHrAdminWhenMissing() {
        when(userAccountRepository.existsByEmailIgnoreCase("hr@company.com")).thenReturn(false);

        AdminUserSeeder seeder = new AdminUserSeeder(
                userAccountRepository, passwordEncoder, true, "HR@company.com", "Secret@123"
        );
        seeder.run(new DefaultApplicationArguments());

        ArgumentCaptor<UserAccount> captor = ArgumentCaptor.forClass(UserAccount.class);
        verify(userAccountRepository).save(captor.capture());

        UserAccount saved = captor.getValue();
        assertThat(saved.getEmail()).isEqualTo("hr@company.com");
        assertThat(saved.getRole()).isEqualTo(Role.HR);
        assertThat(saved.isEnabled()).isTrue();
        assertThat(saved.isMustChangePassword()).isFalse();
        assertThat(saved.getEmployee()).isNull();
        assertThat(passwordEncoder.matches("Secret@123", saved.getPasswordHash())).isTrue();
    }

    @Test
    void skipsWhenAlreadyPresentOrDisabled() {
        when(userAccountRepository.existsByEmailIgnoreCase("hr@company.com")).thenReturn(true);

        AdminUserSeeder existingSeeder = new AdminUserSeeder(
                userAccountRepository, passwordEncoder, true, "hr@company.com", "Secret@123"
        );
        existingSeeder.run(new DefaultApplicationArguments());

        AdminUserSeeder disabledSeeder = new AdminUserSeeder(
                userAccountRepository, passwordEncoder, false, "other@company.com", "Secret@123"
        );
        disabledSeeder.run(new DefaultApplicationArguments());

        verify(userAccountRepository, never()).save(any());
    }

    @Test
    void failsWhenNoHrExistsAndNoCredentialsConfigured() {
        when(userAccountRepository.existsByRole(Role.HR)).thenReturn(false);

        AdminUserSeeder seeder = new AdminUserSeeder(userAccountRepository, passwordEncoder, true, "", "");

        assertThatThrownBy(() -> seeder.run(new DefaultApplicationArguments()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("DEFAULT_HR_PASSWORD");
        verify(userAccountRepository, never()).save(any());
    }

    @Test
    void skipsWhenNoCredentialsConfiguredButHrAlreadyExists() {
        when(userAccountRepository.existsByRole(Role.HR)).thenReturn(true);

        AdminUserSeeder seeder = new AdminUserSeeder(userAccountRepository, passwordEncoder, true, null, null);
        seeder.run(new DefaultApplicationArguments());

        verify(userAccountRepository, never()).save(any());
    }

    @Test
    void rejectsShortSeedPassword() {
        when(userAccountRepository.existsByEmailIgnoreCase("hr@company.com")).thenReturn(false);

        AdminUserSeeder seeder = new AdminUserSeeder(userAccountRepository, passwordEncoder, true, "hr@company.com", "short");

        assertThatThrownBy(() -> seeder.run(new DefaultApplicationArguments()))
                .isInstanceOf(IllegalStateException.class);
        verify(userAccountRepository, never()).save(any());
    }
}
