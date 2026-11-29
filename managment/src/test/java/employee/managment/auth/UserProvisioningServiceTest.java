package employee.managment.auth;

import employee.managment.common.exception.DuplicateFieldException;
import employee.managment.employee.Employee;
import employee.managment.employee.EmployeeStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserProvisioningServiceTest {

    @Mock
    private UserAccountRepository userAccountRepository;

    @Mock
    private SessionManagementService sessionManagementService;

    private PasswordEncoder passwordEncoder;
    private UserProvisioningService service;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder();
        service = new UserProvisioningService(
                userAccountRepository,
                passwordEncoder,
                new TemporaryPasswordGenerator(),
                sessionManagementService
        );
    }

    @Test
    void createAccountForEmployeeHashesTempPasswordAndSetsMustChangePassword() {
        Employee employee = Employee.builder()
                .employeeId(7L)
                .email("Aarav@Company.com")
                .status(EmployeeStatus.ONBOARDING)
                .build();

        when(userAccountRepository.existsByEmailIgnoreCase("aarav@company.com")).thenReturn(false);
        when(userAccountRepository.save(any(UserAccount.class))).thenAnswer(inv -> {
            UserAccount user = inv.getArgument(0);
            user.setId(42L);
            return user;
        });

        UserProvisioningService.ProvisionedAccount result = service.createAccountForEmployee(employee, null);

        ArgumentCaptor<UserAccount> captor = ArgumentCaptor.forClass(UserAccount.class);
        verify(userAccountRepository).save(captor.capture());

        UserAccount saved = captor.getValue();
        assertThat(saved.getEmail()).isEqualTo("aarav@company.com");
        assertThat(saved.getRole()).isEqualTo(Role.EMPLOYEE);
        assertThat(saved.isEnabled()).isTrue();
        assertThat(saved.isMustChangePassword()).isTrue();
        assertThat(saved.getEmployee()).isSameAs(employee);
        assertThat(saved.getPasswordHash()).isNotEqualTo(result.temporaryPassword());
        assertThat(passwordEncoder.matches(result.temporaryPassword(), saved.getPasswordHash())).isTrue();
    }

    @Test
    void createAccountRejectsEmailAlreadyUsedByAnotherAccount() {
        Employee employee = Employee.builder().employeeId(7L).email("hr@company.com").build();
        when(userAccountRepository.existsByEmailIgnoreCase("hr@company.com")).thenReturn(true);

        assertThatThrownBy(() -> service.createAccountForEmployee(employee, Role.EMPLOYEE))
                .isInstanceOf(DuplicateFieldException.class)
                .hasMessageContaining("account with this email already exists");
    }

    @Test
    void syncEmailUpdatesAccountAndExpiresOldSession() {
        UserAccount existing = UserAccount.builder()
                .id(10L)
                .email("old@company.com")
                .role(Role.EMPLOYEE)
                .enabled(true)
                .build();

        when(userAccountRepository.findByEmployee_EmployeeId(7L)).thenReturn(Optional.of(existing));
        when(userAccountRepository.existsByEmailIgnoreCaseAndIdNot("new@company.com", 10L)).thenReturn(false);

        service.syncEmailForEmployee(7L, "new@company.com");

        assertThat(existing.getEmail()).isEqualTo("new@company.com");
        verify(userAccountRepository).save(existing);
        verify(sessionManagementService).expireUserSessions("old@company.com");
    }

    @Test
    void disableAccountForEmployeeDisablesUserAndExpiresSessions() {
        UserAccount existing = UserAccount.builder()
                .id(10L)
                .email("leaving@company.com")
                .role(Role.EMPLOYEE)
                .enabled(true)
                .build();

        when(userAccountRepository.findByEmployee_EmployeeId(7L)).thenReturn(Optional.of(existing));

        service.disableAccountForEmployee(7L);

        assertThat(existing.isEnabled()).isFalse();
        verify(userAccountRepository).save(existing);
        verify(sessionManagementService).expireUserSessions("leaving@company.com");
    }
}
