package employee.managment.employee;

import employee.managment.auth.CurrentUserService;
import employee.managment.common.exception.InvalidStateException;
import employee.managment.employee.dto.EmployeeResponse;
import employee.managment.employee.dto.UpdateMyPhoneRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EmployeeProfileServiceTest {

    @Mock
    private EmployeeRepository employeeRepository;

    @Mock
    private CurrentUserService currentUserService;

    private EmployeeProfileService profileService;

    @BeforeEach
    void setUp() {
        profileService = new EmployeeProfileService(employeeRepository, currentUserService);
    }

    @Test
    void getMyProfileLoadsEmployeeUsingAuthenticatedPrincipalId() {
        Employee employee = sampleEmployee(12L, EmployeeStatus.ACTIVE);
        when(currentUserService.getCurrentEmployeeId()).thenReturn(12L);
        when(employeeRepository.findWithManagerByEmployeeId(12L)).thenReturn(Optional.of(employee));

        EmployeeResponse profile = profileService.getMyProfile();

        assertThat(profile.employeeId()).isEqualTo(12L);
        assertThat(profile.email()).isEqualTo("me@company.com");
    }

    @Test
    void updateMyPhoneUpdatesOnlyPhoneNumberForAuthenticatedEmployee() {
        Employee employee = sampleEmployee(12L, EmployeeStatus.ACTIVE);
        when(currentUserService.getCurrentEmployeeId()).thenReturn(12L);
        when(employeeRepository.findWithManagerByEmployeeId(12L)).thenReturn(Optional.of(employee));
        when(employeeRepository.save(any(Employee.class))).thenAnswer(inv -> inv.getArgument(0));

        EmployeeResponse updated = profileService.updateMyPhone(new UpdateMyPhoneRequest("9999888877"));

        assertThat(updated.phoneNo()).isEqualTo("9999888877");
        assertThat(updated.department()).isEqualTo("Engineering");
        assertThat(updated.salary()).isEqualByComparingTo("75000.00");
    }

    @Test
    void updateMyPhoneRejectsExitedEmployee() {
        Employee exited = sampleEmployee(12L, EmployeeStatus.EXITED);
        when(currentUserService.getCurrentEmployeeId()).thenReturn(12L);
        when(employeeRepository.findWithManagerByEmployeeId(12L)).thenReturn(Optional.of(exited));

        assertThatThrownBy(() -> profileService.updateMyPhone(new UpdateMyPhoneRequest("9999888877")))
                .isInstanceOf(InvalidStateException.class)
                .hasMessageContaining("Exited employee profiles cannot be updated");

        verify(employeeRepository, never()).save(any());
    }

    private Employee sampleEmployee(Long id, EmployeeStatus status) {
        return Employee.builder()
                .employeeId(id)
                .employeeCode(401)
                .firstName("Diya")
                .lastName("Patel")
                .email("me@company.com")
                .phoneNo("9876543210")
                .department("Engineering")
                .designation("Developer")
                .salary(new BigDecimal("75000.00"))
                .joiningDate(LocalDate.of(2024, 5, 1))
                .status(status)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
    }
}
