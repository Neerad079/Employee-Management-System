package employee.managment.auth;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PasswordServiceTest {

    @Mock
    private UserAccountRepository userAccountRepository;

    private PasswordEncoder passwordEncoder;
    private PasswordService passwordService;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder();
        passwordService = new PasswordService(userAccountRepository, passwordEncoder);
    }

    @Test
    void changePasswordHashesNewPasswordAndClearsMustChangeFlag() {
        UserAccount user = UserAccount.builder()
                .id(1L)
                .email("emp@company.com")
                .passwordHash(passwordEncoder.encode("OldPass@123"))
                .role(Role.EMPLOYEE)
                .enabled(true)
                .mustChangePassword(true)
                .build();

        when(userAccountRepository.findById(1L)).thenReturn(Optional.of(user));
        when(userAccountRepository.save(any(UserAccount.class))).thenAnswer(inv -> inv.getArgument(0));

        CustomUserDetails updated = passwordService.changePassword(1L, "OldPass@123", "BrandNew@456");

        verify(userAccountRepository).save(user);
        assertThat(user.isMustChangePassword()).isFalse();
        assertThat(passwordEncoder.matches("BrandNew@456", user.getPasswordHash())).isTrue();
        assertThat(updated.isMustChangePassword()).isFalse();
    }

    @Test
    void changePasswordRejectsIncorrectCurrentPassword() {
        UserAccount user = UserAccount.builder()
                .id(1L)
                .email("emp@company.com")
                .passwordHash(passwordEncoder.encode("Correct@123"))
                .role(Role.EMPLOYEE)
                .enabled(true)
                .mustChangePassword(false)
                .build();

        when(userAccountRepository.findById(1L)).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> passwordService.changePassword(1L, "Wrong@123", "BrandNew@456"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Current password is incorrect");
    }

    @Test
    void changePasswordRejectsShortOrReusedPassword() {
        UserAccount user = UserAccount.builder()
                .id(1L)
                .email("emp@company.com")
                .passwordHash(passwordEncoder.encode("SamePass@123"))
                .role(Role.EMPLOYEE)
                .enabled(true)
                .mustChangePassword(false)
                .build();

        when(userAccountRepository.findById(1L)).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> passwordService.changePassword(1L, "SamePass@123", "short"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("at least 8 characters");

        assertThatThrownBy(() -> passwordService.changePassword(1L, "SamePass@123", "SamePass@123"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("different from your current password");
    }
}
