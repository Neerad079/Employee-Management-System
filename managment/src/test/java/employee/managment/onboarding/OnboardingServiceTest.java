package employee.managment.onboarding;

import employee.managment.audit.AuditService;
import employee.managment.auth.CurrentUserService;
import employee.managment.auth.CustomUserDetails;
import employee.managment.auth.Role;
import employee.managment.auth.UserAccount;
import employee.managment.auth.UserAccountRepository;
import employee.managment.common.TaskOwner;
import employee.managment.common.TaskStatus;
import employee.managment.common.exception.InvalidStateException;
import employee.managment.employee.Employee;
import employee.managment.employee.EmployeeRepository;
import employee.managment.employee.EmployeeStatus;
import employee.managment.notification.NotificationService;
import employee.managment.onboarding.dto.OnboardingTaskResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OnboardingServiceTest {

    @Mock private OnboardingTaskTemplateRepository templateRepository;
    @Mock private OnboardingTaskRepository taskRepository;
    @Mock private EmployeeRepository employeeRepository;
    @Mock private UserAccountRepository userAccountRepository;
    @Mock private CurrentUserService currentUserService;
    @Mock private AuditService auditService;
    @Mock private NotificationService notificationService;

    private OnboardingService onboardingService;

    @BeforeEach
    void setUp() {
        onboardingService = new OnboardingService(
                templateRepository, taskRepository, employeeRepository, userAccountRepository,
                currentUserService, auditService, notificationService
        );
    }

    @Test
    void generateTasksForNewEmployeeCreatesTasksFromTemplatesWithCalculatedDueDates() {
        Employee emp = onboardingEmployee(10L, LocalDate.of(2026, 6, 1));
        List<OnboardingTaskTemplate> templates = List.of(
                OnboardingTaskTemplate.builder().id(1L).title("Sign NDA").owner(TaskOwner.EMPLOYEE).dueAfterDays(1).build(),
                OnboardingTaskTemplate.builder().id(2L).title("Laptop").owner(TaskOwner.HR).dueAfterDays(3).build()
        );
        when(templateRepository.findAllByOrderByDueAfterDaysAscIdAsc()).thenReturn(templates);
        when(taskRepository.saveAll(anyList())).thenAnswer(inv -> inv.getArgument(0));

        List<OnboardingTask> generated = onboardingService.generateTasksForNewEmployee(emp);

        assertThat(generated).hasSize(2);
        assertThat(generated.get(0).getTitle()).isEqualTo("Sign NDA");
        assertThat(generated.get(0).getStatus()).isEqualTo(TaskStatus.PENDING);
        assertThat(generated.get(0).getDueDate()).isEqualTo(LocalDate.of(2026, 6, 2));
        assertThat(generated.get(1).getDueDate()).isEqualTo(LocalDate.of(2026, 6, 4));
    }

    @Test
    void completeMyTaskAllowsOwnerOnEmployeeTaskAndBlocksOtherUsersOrHrTasks() {
        Employee owner = onboardingEmployee(10L, LocalDate.of(2026, 6, 1));
        OnboardingTask empTask = OnboardingTask.builder()
                .id(1L).employee(owner).title("Submit KYC")
                .owner(TaskOwner.EMPLOYEE).status(TaskStatus.PENDING)
                .dueDate(LocalDate.of(2026, 6, 4)).build();
        OnboardingTask hrTask = OnboardingTask.builder()
                .id(2L).employee(owner).title("Provision Laptop")
                .owner(TaskOwner.HR).status(TaskStatus.PENDING)
                .dueDate(LocalDate.of(2026, 6, 3)).build();

        // Different employee -> 403
        when(currentUserService.getCurrentEmployeeId()).thenReturn(99L);
        when(taskRepository.findWithDetailsById(1L)).thenReturn(Optional.of(empTask));
        assertThatThrownBy(() -> onboardingService.completeMyTask(1L))
                .isInstanceOf(AccessDeniedException.class);

        // Correct employee on HR-owned task -> 403
        when(currentUserService.getCurrentEmployeeId()).thenReturn(10L);
        when(taskRepository.findWithDetailsById(2L)).thenReturn(Optional.of(hrTask));
        assertThatThrownBy(() -> onboardingService.completeMyTask(2L))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("owned by HR");

        // Correct employee on EMPLOYEE-owned PENDING task -> succeeds
        when(taskRepository.save(any(OnboardingTask.class))).thenAnswer(inv -> inv.getArgument(0));
        OnboardingTaskResponse done = onboardingService.completeMyTask(1L);
        assertThat(done.status()).isEqualTo(TaskStatus.DONE);
        assertThat(done.completedAt()).isNotNull();

        // Completing an already DONE task -> 409 InvalidStateException
        assertThatThrownBy(() -> onboardingService.completeMyTask(1L))
                .isInstanceOf(InvalidStateException.class);
    }

    @Test
    void verifyTaskRequiresDoneStatusAndBlocksSelfVerification() {
        Employee emp = onboardingEmployee(10L, LocalDate.of(2026, 6, 1));
        OnboardingTask pendingTask = OnboardingTask.builder()
                .id(1L).employee(emp).title("Sign NDA")
                .owner(TaskOwner.EMPLOYEE).status(TaskStatus.PENDING)
                .dueDate(LocalDate.of(2026, 6, 2)).build();

        CustomUserDetails hr = new CustomUserDetails(1L, "hr@company.com", "h", Role.HR, true, false, null);
        when(currentUserService.getCurrentUser()).thenReturn(hr);
        when(taskRepository.findWithDetailsById(1L)).thenReturn(Optional.of(pendingTask));

        // Cannot verify PENDING task
        assertThatThrownBy(() -> onboardingService.verifyTask(1L))
                .isInstanceOf(InvalidStateException.class)
                .hasMessageContaining("must be DONE");

        // Self-verification blocked
        pendingTask.setStatus(TaskStatus.DONE);
        CustomUserDetails selfHr = new CustomUserDetails(5L, "self@company.com", "h", Role.HR, true, false, 10L);
        when(currentUserService.getCurrentUser()).thenReturn(selfHr);
        assertThatThrownBy(() -> onboardingService.verifyTask(1L))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("own onboarding tasks");
    }

    @Test
    void verifyTaskAutomaticallyTransitionsEmployeeToActiveWhenAllTasksVerified() {
        Employee emp = onboardingEmployee(10L, LocalDate.of(2026, 6, 1));
        OnboardingTask lastTask = OnboardingTask.builder()
                .id(4L).employee(emp).title("HR Orientation")
                .owner(TaskOwner.HR).status(TaskStatus.DONE)
                .dueDate(LocalDate.of(2026, 6, 6)).build();
        CustomUserDetails hr = new CustomUserDetails(1L, "hr@company.com", "h", Role.HR, true, false, null);
        UserAccount hrAccount = UserAccount.builder().id(1L).email("hr@company.com").role(Role.HR).build();

        when(currentUserService.getCurrentUser()).thenReturn(hr);
        when(taskRepository.findWithDetailsById(4L)).thenReturn(Optional.of(lastTask));
        when(userAccountRepository.findById(1L)).thenReturn(Optional.of(hrAccount));
        when(taskRepository.save(any(OnboardingTask.class))).thenAnswer(inv -> inv.getArgument(0));
        when(taskRepository.countByEmployee_EmployeeId(10L)).thenReturn(4L);
        when(taskRepository.countByEmployee_EmployeeIdAndStatusNot(10L, TaskStatus.VERIFIED)).thenReturn(0L);

        OnboardingTaskResponse response = onboardingService.verifyTask(4L);

        assertThat(response.status()).isEqualTo(TaskStatus.VERIFIED);
        assertThat(response.verifiedByEmail()).isEqualTo("hr@company.com");
        assertThat(response.employeeStatus()).isEqualTo(EmployeeStatus.ACTIVE);

        ArgumentCaptor<Employee> empCaptor = ArgumentCaptor.forClass(Employee.class);
        verify(employeeRepository).save(empCaptor.capture());
        assertThat(empCaptor.getValue().getStatus()).isEqualTo(EmployeeStatus.ACTIVE);
        verify(auditService).record(eq(employee.managment.audit.AuditAction.ONBOARDING_COMPLETED),
                eq("EMPLOYEE"), eq(10L), anyString());
        verify(notificationService).sendOnboardingCompletedEmail(emp.getEmail(), emp.getFullName());
    }

    @Test
    void verifyTaskKeepsEmployeeOnboardingWhenUnverifiedTasksRemain() {
        Employee emp = onboardingEmployee(10L, LocalDate.of(2026, 6, 1));
        OnboardingTask firstTask = OnboardingTask.builder()
                .id(1L).employee(emp).title("Sign NDA")
                .owner(TaskOwner.EMPLOYEE).status(TaskStatus.DONE)
                .dueDate(LocalDate.of(2026, 6, 2)).build();
        CustomUserDetails hr = new CustomUserDetails(1L, "hr@company.com", "h", Role.HR, true, false, null);
        UserAccount hrAccount = UserAccount.builder().id(1L).email("hr@company.com").role(Role.HR).build();

        when(currentUserService.getCurrentUser()).thenReturn(hr);
        when(taskRepository.findWithDetailsById(1L)).thenReturn(Optional.of(firstTask));
        when(userAccountRepository.findById(1L)).thenReturn(Optional.of(hrAccount));
        when(taskRepository.save(any(OnboardingTask.class))).thenAnswer(inv -> inv.getArgument(0));
        when(taskRepository.countByEmployee_EmployeeId(10L)).thenReturn(4L);
        when(taskRepository.countByEmployee_EmployeeIdAndStatusNot(10L, TaskStatus.VERIFIED)).thenReturn(3L);

        OnboardingTaskResponse response = onboardingService.verifyTask(1L);

        assertThat(response.status()).isEqualTo(TaskStatus.VERIFIED);
        assertThat(response.employeeStatus()).isEqualTo(EmployeeStatus.ONBOARDING);
        verify(employeeRepository, never()).save(any());
    }

    private Employee onboardingEmployee(Long id, LocalDate joiningDate) {
        return Employee.builder()
                .employeeId(id).employeeCode(200 + id.intValue())
                .firstName("Diya").lastName("Kapoor").email("diya@company.com")
                .joiningDate(joiningDate).status(EmployeeStatus.ONBOARDING).build();
    }
}
