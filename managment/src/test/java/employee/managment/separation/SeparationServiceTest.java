package employee.managment.separation;

import employee.managment.audit.AuditService;
import employee.managment.auth.CurrentUserService;
import employee.managment.auth.CustomUserDetails;
import employee.managment.auth.Role;
import employee.managment.auth.UserAccount;
import employee.managment.auth.UserAccountRepository;
import employee.managment.auth.UserProvisioningService;
import employee.managment.common.TaskOwner;
import employee.managment.common.TaskStatus;
import employee.managment.common.exception.InvalidStateException;
import employee.managment.employee.Employee;
import employee.managment.employee.EmployeeRepository;
import employee.managment.employee.EmployeeStatus;
import employee.managment.leave.LeaveRequestService;
import employee.managment.notification.NotificationService;
import employee.managment.separation.dto.AcceptSeparationRequest;
import employee.managment.separation.dto.ExitTaskResponse;
import employee.managment.separation.dto.SeparationDetailResponse;
import employee.managment.separation.dto.SeparationRequestResponse;
import employee.managment.separation.dto.SubmitSeparationRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SeparationServiceTest {

    @Mock private SeparationRequestRepository separationRepository;
    @Mock private ExitTaskTemplateRepository exitTemplateRepository;
    @Mock private ExitTaskRepository exitTaskRepository;
    @Mock private EmployeeRepository employeeRepository;
    @Mock private UserAccountRepository userAccountRepository;
    @Mock private CurrentUserService currentUserService;
    @Mock private UserProvisioningService userProvisioningService;
    @Mock private LeaveRequestService leaveRequestService;
    @Mock private AuditService auditService;
    @Mock private NotificationService notificationService;

    private SeparationService service;

    private final Clock fixedClock = Clock.fixed(Instant.parse("2027-04-01T09:00:00Z"), ZoneOffset.UTC);

    @BeforeEach
    void setUp() {
        service = new SeparationService(
                separationRepository, exitTemplateRepository, exitTaskRepository,
                employeeRepository, userAccountRepository, currentUserService,
                userProvisioningService, leaveRequestService, auditService,
                notificationService, fixedClock
        );
    }

    @Test
    void submitSeparationValidatesActiveStatusNoOpenRequestAndFutureDate() {
        Employee onboarding = employee(10L, EmployeeStatus.ONBOARDING);
        Employee active = employee(10L, EmployeeStatus.ACTIVE);

        when(currentUserService.getCurrentEmployeeId()).thenReturn(10L);
        when(employeeRepository.findById(10L)).thenReturn(Optional.of(onboarding));

        // Non-ACTIVE employee blocked
        assertThatThrownBy(() -> service.submitSeparation(
                new SubmitSeparationRequest("Better opportunity", LocalDate.of(2027, 4, 30))))
                .isInstanceOf(InvalidStateException.class)
                .hasMessageContaining("Only ACTIVE employees");

        // Duplicate open request blocked
        when(employeeRepository.findById(10L)).thenReturn(Optional.of(active));
        when(separationRepository.existsByEmployee_EmployeeIdAndStatusIn(eq(10L), any())).thenReturn(true);
        assertThatThrownBy(() -> service.submitSeparation(
                new SubmitSeparationRequest("Better opportunity", LocalDate.of(2027, 4, 30))))
                .isInstanceOf(InvalidStateException.class)
                .hasMessageContaining("open separation request");

        // Past requestedLastDay blocked
        when(separationRepository.existsByEmployee_EmployeeIdAndStatusIn(eq(10L), any())).thenReturn(false);
        assertThatThrownBy(() -> service.submitSeparation(
                new SubmitSeparationRequest("Better opportunity", LocalDate.of(2027, 3, 31))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("today or later");

        // Valid request -> SUBMITTED
        when(separationRepository.save(any(SeparationRequest.class))).thenAnswer(inv -> {
            SeparationRequest r = inv.getArgument(0);
            r.setId(50L);
            return r;
        });
        SeparationRequestResponse created = service.submitSeparation(
                new SubmitSeparationRequest("Higher studies", LocalDate.of(2027, 4, 30)));
        assertThat(created.id()).isEqualTo(50L);
        assertThat(created.status()).isEqualTo(SeparationStatus.SUBMITTED);
    }

    @Test
    void acceptSeparationMovesEmployeeToNoticePeriodAndGeneratesExitTasks() {
        Employee emp = employee(10L, EmployeeStatus.ACTIVE);
        SeparationRequest sep = SeparationRequest.builder()
                .id(50L).employee(emp).reason("Relocation")
                .requestedLastDay(LocalDate.of(2027, 4, 30))
                .status(SeparationStatus.SUBMITTED).build();

        CustomUserDetails hr = new CustomUserDetails(1L, "hr@company.com", "h", Role.HR, true, false, null);
        List<ExitTaskTemplate> templates = List.of(
                ExitTaskTemplate.builder().id(1L).title("Handover").owner(TaskOwner.EMPLOYEE).dueAfterDays(5).build(),
                ExitTaskTemplate.builder().id(2L).title("Revoke VPN").owner(TaskOwner.HR).dueAfterDays(7).build()
        );

        when(currentUserService.getCurrentUser()).thenReturn(hr);
        when(separationRepository.findWithEmployeeById(50L)).thenReturn(Optional.of(sep));

        // Past approvedLastDay rejected
        assertThatThrownBy(() -> service.acceptSeparation(
                50L, new AcceptSeparationRequest(LocalDate.of(2027, 3, 25), "Too early")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("today or later");

        when(separationRepository.save(any(SeparationRequest.class))).thenAnswer(inv -> inv.getArgument(0));
        when(exitTemplateRepository.findAllByOrderByDueAfterDaysAscIdAsc()).thenReturn(templates);
        when(exitTaskRepository.saveAll(anyList())).thenAnswer(inv -> inv.getArgument(0));
        when(exitTaskRepository.findBySeparationRequest_IdOrderByDueDateAscIdAsc(50L)).thenReturn(List.of(
                ExitTask.builder().id(101L).employee(emp).separationRequest(sep).title("Handover")
                        .owner(TaskOwner.EMPLOYEE).status(TaskStatus.PENDING).dueDate(LocalDate.of(2027, 4, 6)).build(),
                ExitTask.builder().id(102L).employee(emp).separationRequest(sep).title("Revoke VPN")
                        .owner(TaskOwner.HR).status(TaskStatus.PENDING).dueDate(LocalDate.of(2027, 4, 8)).build()
        ));

        SeparationDetailResponse detail = service.acceptSeparation(
                50L, new AcceptSeparationRequest(LocalDate.of(2027, 4, 30), "Approved"));

        assertThat(detail.separation().status()).isEqualTo(SeparationStatus.ACCEPTED);
        assertThat(emp.getStatus()).isEqualTo(EmployeeStatus.NOTICE_PERIOD);
        assertThat(detail.exitTasks()).hasSize(2);
        verify(exitTaskRepository).saveAll(anyList());
    }

    @Test
    void rejectSeparationRequiresCommentAndBlocksSelfReview() {
        Employee emp = employee(10L, EmployeeStatus.ACTIVE);
        SeparationRequest sep = SeparationRequest.builder()
                .id(50L).employee(emp).reason("Relocation")
                .requestedLastDay(LocalDate.of(2027, 4, 30))
                .status(SeparationStatus.SUBMITTED).build();

        CustomUserDetails selfHr = new CustomUserDetails(5L, "self@company.com", "h", Role.HR, true, false, 10L);
        when(currentUserService.getCurrentUser()).thenReturn(selfHr);
        when(separationRepository.findWithEmployeeById(50L)).thenReturn(Optional.of(sep));

        assertThatThrownBy(() -> service.rejectSeparation(50L, "Self reject"))
                .isInstanceOf(AccessDeniedException.class);

        CustomUserDetails hr = new CustomUserDetails(1L, "hr@company.com", "h", Role.HR, true, false, null);
        when(currentUserService.getCurrentUser()).thenReturn(hr);

        assertThatThrownBy(() -> service.rejectSeparation(50L, "   "))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("comment is mandatory");

        when(separationRepository.save(any(SeparationRequest.class))).thenAnswer(inv -> inv.getArgument(0));
        SeparationRequestResponse rejected = service.rejectSeparation(50L, "Need retention discussion");
        assertThat(rejected.status()).isEqualTo(SeparationStatus.REJECTED);
        assertThat(emp.getStatus()).isEqualTo(EmployeeStatus.ACTIVE);
    }

    @Test
    void withdrawRevertsNoticePeriodToActiveAndBlocksCompleted() {
        Employee emp = employee(10L, EmployeeStatus.NOTICE_PERIOD);
        SeparationRequest inClearance = SeparationRequest.builder()
                .id(50L).employee(emp).status(SeparationStatus.IN_CLEARANCE).build();

        when(currentUserService.getCurrentEmployeeId()).thenReturn(99L);
        when(separationRepository.findWithEmployeeById(50L)).thenReturn(Optional.of(inClearance));
        assertThatThrownBy(() -> service.withdrawMySeparation(50L))
                .isInstanceOf(AccessDeniedException.class);

        when(currentUserService.getCurrentEmployeeId()).thenReturn(10L);
        when(separationRepository.save(any(SeparationRequest.class))).thenAnswer(inv -> inv.getArgument(0));

        SeparationRequestResponse withdrawn = service.withdrawMySeparation(50L);
        assertThat(withdrawn.status()).isEqualTo(SeparationStatus.WITHDRAWN);
        assertThat(emp.getStatus()).isEqualTo(EmployeeStatus.ACTIVE);
        verify(employeeRepository).save(emp);

        // Withdrawing a COMPLETED separation throws 409 InvalidStateException
        inClearance.setStatus(SeparationStatus.COMPLETED);
        assertThatThrownBy(() -> service.withdrawMySeparation(50L))
                .isInstanceOf(InvalidStateException.class);
    }

    @Test
    void completeExitTaskAutoAdvancesAcceptedSeparationToInClearance() {
        Employee emp = employee(10L, EmployeeStatus.NOTICE_PERIOD);
        SeparationRequest accepted = SeparationRequest.builder()
                .id(50L).employee(emp).status(SeparationStatus.ACCEPTED).build();
        ExitTask empTask = ExitTask.builder()
                .id(101L).employee(emp).separationRequest(accepted)
                .title("Handover").owner(TaskOwner.EMPLOYEE).status(TaskStatus.PENDING)
                .dueDate(LocalDate.of(2027, 4, 6)).build();

        when(currentUserService.getCurrentEmployeeId()).thenReturn(10L);
        when(exitTaskRepository.findWithDetailsById(101L)).thenReturn(Optional.of(empTask));
        when(exitTaskRepository.save(any(ExitTask.class))).thenAnswer(inv -> inv.getArgument(0));

        ExitTaskResponse done = service.completeMyExitTask(101L);

        assertThat(done.status()).isEqualTo(TaskStatus.DONE);
        assertThat(accepted.getStatus()).isEqualTo(SeparationStatus.IN_CLEARANCE);
        verify(separationRepository).save(accepted);
    }

    @Test
    void completeSeparationBlocksPendingTasksAndAtomicallyDisablesAccountAndCancelsLeaves() {
        Employee emp = employee(10L, EmployeeStatus.NOTICE_PERIOD);
        LocalDate lastDay = LocalDate.of(2027, 4, 30);
        SeparationRequest inClearance = SeparationRequest.builder()
                .id(50L).employee(emp).approvedLastDay(lastDay).status(SeparationStatus.IN_CLEARANCE).build();
        CustomUserDetails hr = new CustomUserDetails(1L, "hr@company.com", "h", Role.HR, true, false, null);

        when(currentUserService.getCurrentUser()).thenReturn(hr);
        when(separationRepository.findWithEmployeeById(50L)).thenReturn(Optional.of(inClearance));
        when(exitTaskRepository.countBySeparationRequest_IdAndStatus(50L, TaskStatus.PENDING)).thenReturn(1L);

        // Blocked while 1 exit task is still PENDING
        assertThatThrownBy(() -> service.completeSeparation(50L))
                .isInstanceOf(InvalidStateException.class)
                .hasMessageContaining("still pending");
        verifyNoInteractions(userProvisioningService, leaveRequestService);

        // Once 0 tasks remain PENDING -> atomically completes, disables account, expires sessions, cancels pending leaves
        when(exitTaskRepository.countBySeparationRequest_IdAndStatus(50L, TaskStatus.PENDING)).thenReturn(0L);
        when(separationRepository.save(any(SeparationRequest.class))).thenAnswer(inv -> inv.getArgument(0));
        when(exitTaskRepository.findBySeparationRequest_IdOrderByDueDateAscIdAsc(50L)).thenReturn(List.of());

        SeparationDetailResponse completed = service.completeSeparation(50L);

        assertThat(completed.separation().status()).isEqualTo(SeparationStatus.COMPLETED);
        assertThat(emp.getStatus()).isEqualTo(EmployeeStatus.EXITED);
        assertThat(emp.getExitDate()).isEqualTo(lastDay);
        verify(userProvisioningService).disableAccountForEmployee(10L);
        verify(leaveRequestService).cancelAllPendingRequestsForEmployee(10L);
    }

    private Employee employee(Long id, EmployeeStatus status) {
        return Employee.builder()
                .employeeId(id).employeeCode(600 + id.intValue())
                .firstName("Siddharth").lastName("Menon").email("sid@company.com")
                .phoneNo("9876543210").department("Engineering").designation("Engineer")
                .salary(new BigDecimal("95000.00")).joiningDate(LocalDate.of(2025, 1, 1))
                .status(status).build();
    }
}
