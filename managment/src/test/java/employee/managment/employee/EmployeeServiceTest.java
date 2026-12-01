package employee.managment.employee;

import employee.managment.audit.AuditAction;
import employee.managment.audit.AuditService;
import employee.managment.auth.Role;
import employee.managment.auth.UserProvisioningService;
import employee.managment.common.exception.DuplicateFieldException;
import employee.managment.common.exception.InvalidStateException;
import employee.managment.common.exception.ResourceNotFoundException;
import employee.managment.employee.dto.CreateEmployeeRequest;
import employee.managment.employee.dto.CreatedEmployeeResponse;
import employee.managment.employee.dto.EmployeeResponse;
import employee.managment.employee.dto.UpdateEmployeeRequest;
import employee.managment.notification.NotificationService;
import employee.managment.onboarding.OnboardingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EmployeeServiceTest {

    @Mock
    private EmployeeRepository employeeRepository;

    @Mock
    private UserProvisioningService userProvisioningService;

    @Mock
    private OnboardingService onboardingService;

    @Mock
    private AuditService auditService;

    @Mock
    private NotificationService notificationService;

    private EmployeeService employeeService;

    @BeforeEach
    void setUp() {
        employeeService = new EmployeeService(
                employeeRepository, userProvisioningService, onboardingService, auditService, notificationService
        );
    }

    @Test
    void createEmployeeSetsOnboardingStatusNormalizesEmailAndProvisionsAccount() {
        Employee manager = buildEmployee(1L, 100, "Priya", "Nair", "priya@company.com", EmployeeStatus.ACTIVE);
        CreateEmployeeRequest request = new CreateEmployeeRequest(
                101, "Aarav", "Sharma", "Aarav.Sharma@Company.COM", "9876543210",
                "Engineering", "Backend Engineer", new BigDecimal("85000.00"),
                LocalDate.of(2025, 1, 15), 1L, Role.EMPLOYEE
        );

        when(employeeRepository.existsByEmployeeCode(101)).thenReturn(false);
        when(employeeRepository.existsByEmailIgnoreCase("aarav.sharma@company.com")).thenReturn(false);
        when(employeeRepository.findById(1L)).thenReturn(Optional.of(manager));
        when(employeeRepository.save(any(Employee.class))).thenAnswer(inv -> {
            Employee saved = inv.getArgument(0);
            saved.setEmployeeId(2L);
            saved.setCreatedAt(LocalDateTime.now());
            saved.setUpdatedAt(LocalDateTime.now());
            return saved;
        });
        when(userProvisioningService.createAccountForEmployee(any(Employee.class), eq(Role.EMPLOYEE)))
                .thenReturn(new UserProvisioningService.ProvisionedAccount(
                        50L, "aarav.sharma@company.com", Role.EMPLOYEE, "TmpPass@9876", true
                ));

        CreatedEmployeeResponse created = employeeService.createEmployee(request);

        ArgumentCaptor<Employee> captor = ArgumentCaptor.forClass(Employee.class);
        verify(employeeRepository).save(captor.capture());
        assertThat(captor.getValue().getStatus()).isEqualTo(EmployeeStatus.ONBOARDING);
        assertThat(captor.getValue().getEmail()).isEqualTo("aarav.sharma@company.com");
        assertThat(created.employee().status()).isEqualTo(EmployeeStatus.ONBOARDING);
        assertThat(created.employee().managerId()).isEqualTo(1L);
        assertThat(created.employee().managerName()).isEqualTo("Priya Nair");
        assertThat(created.temporaryPassword()).isEqualTo("TmpPass@9876");
        assertThat(created.mustChangePassword()).isTrue();
        assertThat(created.accountRole()).isEqualTo(Role.EMPLOYEE);
        verify(onboardingService).generateTasksForNewEmployee(any(Employee.class));
        verify(auditService).record(eq(AuditAction.EMPLOYEE_CREATED), eq("EMPLOYEE"), eq(2L), anyString());
        verify(notificationService).sendWelcomeEmail("aarav.sharma@company.com", "Aarav Sharma");
    }

    @Test
    void createEmployeeThrowsWhenEmployeeCodeExists() {
        CreateEmployeeRequest request = sampleCreateRequest(101, "test@company.com", null);
        when(employeeRepository.existsByEmployeeCode(101)).thenReturn(true);

        assertThatThrownBy(() -> employeeService.createEmployee(request))
                .isInstanceOf(DuplicateFieldException.class)
                .hasMessage("Employee code already exists")
                .extracting(ex -> ((DuplicateFieldException) ex).getField())
                .isEqualTo("employeeCode");

        verify(employeeRepository, never()).save(any());
        verifyNoInteractions(userProvisioningService);
    }

    @Test
    void createEmployeeThrowsWhenEmailExists() {
        CreateEmployeeRequest request = sampleCreateRequest(101, "Dup@Company.com", null);
        when(employeeRepository.existsByEmployeeCode(101)).thenReturn(false);
        when(employeeRepository.existsByEmailIgnoreCase("dup@company.com")).thenReturn(true);

        assertThatThrownBy(() -> employeeService.createEmployee(request))
                .isInstanceOf(DuplicateFieldException.class)
                .hasMessage("Email already exists")
                .extracting(ex -> ((DuplicateFieldException) ex).getField())
                .isEqualTo("email");
    }

    @Test
    void createEmployeeRejectsExitedManager() {
        Employee exitedManager = buildEmployee(1L, 100, "Former", "Lead", "former@company.com", EmployeeStatus.EXITED);
        CreateEmployeeRequest request = sampleCreateRequest(102, "new@company.com", 1L);

        when(employeeRepository.existsByEmployeeCode(102)).thenReturn(false);
        when(employeeRepository.existsByEmailIgnoreCase("new@company.com")).thenReturn(false);
        when(employeeRepository.findById(1L)).thenReturn(Optional.of(exitedManager));

        assertThatThrownBy(() -> employeeService.createEmployee(request))
                .isInstanceOf(InvalidStateException.class)
                .hasMessageContaining("exited employee as manager");
    }

    @Test
    void updateEmployeeSyncsEmailToLinkedUserAccount() {
        Employee existing = buildEmployee(5L, 105, "Riya", "Sen", "old@company.com", EmployeeStatus.ACTIVE);
        UpdateEmployeeRequest request = sampleUpdateRequest(105, "New.Riya@Company.com", null);

        when(employeeRepository.findWithManagerByEmployeeId(5L)).thenReturn(Optional.of(existing));
        when(employeeRepository.existsByEmployeeCodeAndEmployeeIdNot(105, 5L)).thenReturn(false);
        when(employeeRepository.existsByEmailIgnoreCaseAndEmployeeIdNot("new.riya@company.com", 5L)).thenReturn(false);
        when(employeeRepository.save(any(Employee.class))).thenAnswer(inv -> inv.getArgument(0));

        EmployeeResponse updated = employeeService.updateEmployee(5L, request);

        assertThat(updated.email()).isEqualTo("new.riya@company.com");
        verify(userProvisioningService).syncEmailForEmployee(5L, "new.riya@company.com");
    }

    @Test
    void updateEmployeeRejectsExitedEmployeeAsReadOnly() {
        Employee exited = buildEmployee(5L, 105, "Riya", "Sen", "riya@company.com", EmployeeStatus.EXITED);
        UpdateEmployeeRequest request = sampleUpdateRequest(105, "riya@company.com", null);

        when(employeeRepository.findWithManagerByEmployeeId(5L)).thenReturn(Optional.of(exited));

        assertThatThrownBy(() -> employeeService.updateEmployee(5L, request))
                .isInstanceOf(InvalidStateException.class)
                .hasMessageContaining("read-only");

        verify(employeeRepository, never()).save(any());
    }

    @Test
    void updateEmployeeChecksDuplicatesExcludingSelf() {
        Employee existing = buildEmployee(5L, 105, "Riya", "Sen", "riya@company.com", EmployeeStatus.ACTIVE);
        UpdateEmployeeRequest request = sampleUpdateRequest(999, "taken@company.com", null);

        when(employeeRepository.findWithManagerByEmployeeId(5L)).thenReturn(Optional.of(existing));
        when(employeeRepository.existsByEmployeeCodeAndEmployeeIdNot(999, 5L)).thenReturn(false);
        when(employeeRepository.existsByEmailIgnoreCaseAndEmployeeIdNot("taken@company.com", 5L)).thenReturn(true);

        assertThatThrownBy(() -> employeeService.updateEmployee(5L, request))
                .isInstanceOf(DuplicateFieldException.class)
                .hasMessage("Email already exists");
    }

    @Test
    void updateEmployeeRejectsSelfAsManager() {
        Employee existing = buildEmployee(5L, 105, "Riya", "Sen", "riya@company.com", EmployeeStatus.ACTIVE);
        UpdateEmployeeRequest request = sampleUpdateRequest(105, "riya@company.com", 5L);

        when(employeeRepository.findWithManagerByEmployeeId(5L)).thenReturn(Optional.of(existing));
        when(employeeRepository.existsByEmployeeCodeAndEmployeeIdNot(105, 5L)).thenReturn(false);
        when(employeeRepository.existsByEmailIgnoreCaseAndEmployeeIdNot("riya@company.com", 5L)).thenReturn(false);

        assertThatThrownBy(() -> employeeService.updateEmployee(5L, request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("own manager");
    }

    @Test
    void updateEmployeeThrowsNotFoundWhenMissing() {
        when(employeeRepository.findWithManagerByEmployeeId(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> employeeService.updateEmployee(99L, sampleUpdateRequest(105, "a@b.com", null)))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Employee with id 99 not found");
    }

    @Test
    void transitionStatusToExitedSetsExitDateAndDisablesAccount() {
        Employee emp = buildEmployee(3L, 103, "Kabir", "Mehta", "kabir@company.com", EmployeeStatus.NOTICE_PERIOD);
        when(employeeRepository.findWithManagerByEmployeeId(3L)).thenReturn(Optional.of(emp));
        when(employeeRepository.save(any(Employee.class))).thenAnswer(inv -> inv.getArgument(0));

        EmployeeResponse response = employeeService.transitionStatus(3L, EmployeeStatus.EXITED);

        assertThat(response.status()).isEqualTo(EmployeeStatus.EXITED);
        assertThat(response.exitDate()).isEqualTo(LocalDate.now());
        verify(userProvisioningService).disableAccountForEmployee(3L);
    }

    @Test
    void transitionStatusThrowsOnIllegalTransition() {
        Employee emp = buildEmployee(3L, 103, "Kabir", "Mehta", "kabir@company.com", EmployeeStatus.ONBOARDING);
        when(employeeRepository.findWithManagerByEmployeeId(3L)).thenReturn(Optional.of(emp));

        assertThatThrownBy(() -> employeeService.transitionStatus(3L, EmployeeStatus.EXITED))
                .isInstanceOf(InvalidStateException.class)
                .hasMessageContaining("ONBOARDING to EXITED");
        verifyNoInteractions(userProvisioningService);
    }

    @Test
    void deactivateEmployeeSoftDeletesAndDisablesLinkedAccount() {
        Employee emp = buildEmployee(4L, 104, "Meera", "Iyer", "meera@company.com", EmployeeStatus.ACTIVE);
        when(employeeRepository.findWithManagerByEmployeeId(4L)).thenReturn(Optional.of(emp));
        when(employeeRepository.save(any(Employee.class))).thenAnswer(inv -> inv.getArgument(0));

        EmployeeResponse response = employeeService.deactivateEmployee(4L);

        assertThat(response.status()).isEqualTo(EmployeeStatus.EXITED);
        assertThat(response.exitDate()).isEqualTo(LocalDate.now());
        verify(userProvisioningService).disableAccountForEmployee(4L);
        verify(employeeRepository, never()).deleteById(any());
        verify(employeeRepository, never()).delete(any());
    }

    @Test
    void deactivateEmployeeThrowsWhenAlreadyExited() {
        Employee emp = buildEmployee(4L, 104, "Meera", "Iyer", "meera@company.com", EmployeeStatus.EXITED);
        when(employeeRepository.findWithManagerByEmployeeId(4L)).thenReturn(Optional.of(emp));

        assertThatThrownBy(() -> employeeService.deactivateEmployee(4L))
                .isInstanceOf(InvalidStateException.class)
                .hasMessageContaining("already exited");
    }

    private CreateEmployeeRequest sampleCreateRequest(int code, String email, Long managerId) {
        return new CreateEmployeeRequest(
                code, "Test", "User", email, "9876543210",
                "Engineering", "Engineer", new BigDecimal("60000.00"),
                LocalDate.of(2024, 6, 1), managerId
        );
    }

    private UpdateEmployeeRequest sampleUpdateRequest(int code, String email, Long managerId) {
        return new UpdateEmployeeRequest(
                code, "Test", "User", email, "9876543210",
                "Engineering", "Senior Engineer", new BigDecimal("70000.00"),
                LocalDate.of(2024, 6, 1), managerId
        );
    }

    private Employee buildEmployee(Long id, int code, String first, String last, String email, EmployeeStatus status) {
        return Employee.builder()
                .employeeId(id)
                .employeeCode(code)
                .firstName(first)
                .lastName(last)
                .email(email)
                .phoneNo("9876543210")
                .department("Engineering")
                .designation("Engineer")
                .salary(new BigDecimal("75000.00"))
                .joiningDate(LocalDate.of(2024, 1, 10))
                .status(status)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
    }
}
