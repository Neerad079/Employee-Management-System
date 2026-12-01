package employee.managment.leave;

import employee.managment.audit.AuditService;
import employee.managment.auth.CurrentUserService;
import employee.managment.auth.CustomUserDetails;
import employee.managment.auth.Role;
import employee.managment.auth.UserAccount;
import employee.managment.auth.UserAccountRepository;
import employee.managment.common.exception.InsufficientBalanceException;
import employee.managment.common.exception.InvalidStateException;
import employee.managment.employee.Employee;
import employee.managment.employee.EmployeeRepository;
import employee.managment.employee.EmployeeStatus;
import employee.managment.leave.dto.ApplyLeaveRequest;
import employee.managment.leave.dto.LeaveRequestResponse;
import employee.managment.notification.NotificationService;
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
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LeaveRequestServiceTest {

    @Mock private LeaveRequestRepository leaveRequestRepository;
    @Mock private LeaveBalanceRepository leaveBalanceRepository;
    @Mock private LeaveTypeRepository leaveTypeRepository;
    @Mock private EmployeeRepository employeeRepository;
    @Mock private UserAccountRepository userAccountRepository;
    @Mock private WorkingDaysCalculator workingDaysCalculator;
    @Mock private CurrentUserService currentUserService;
    @Mock private AuditService auditService;
    @Mock private NotificationService notificationService;

    private LeaveRequestService service;

    // Fixed "today" = 2027-02-01 (Monday)
    private final Clock fixedClock = Clock.fixed(Instant.parse("2027-02-01T09:00:00Z"), ZoneOffset.UTC);

    @BeforeEach
    void setUp() {
        service = new LeaveRequestService(
                leaveRequestRepository, leaveBalanceRepository, leaveTypeRepository,
                employeeRepository, userAccountRepository, workingDaysCalculator,
                currentUserService, auditService, notificationService, fixedClock
        );
    }

    @Test
    void applyForLeaveSucceedsWithValidWorkingDaysAndBalance() {
        Employee emp = activeEmployee(10L);
        LeaveType annual = leaveType(1L, "Annual Leave", 12);
        LeaveBalance balance = LeaveBalance.builder()
                .id(100L).employee(emp).leaveType(annual).year(2027).allocated(12).used(2).build();

        LocalDate start = LocalDate.of(2027, 2, 8);
        LocalDate end = LocalDate.of(2027, 2, 10);

        when(currentUserService.getCurrentEmployeeId()).thenReturn(10L);
        when(employeeRepository.findById(10L)).thenReturn(Optional.of(emp));
        when(leaveTypeRepository.findById(1L)).thenReturn(Optional.of(annual));
        when(workingDaysCalculator.countWorkingDays(start, end)).thenReturn(3);
        when(leaveRequestRepository.existsOverlappingRequest(eq(10L), any(), eq(start), eq(end))).thenReturn(false);
        when(leaveBalanceRepository.findByEmployee_EmployeeIdAndLeaveType_IdAndYear(10L, 1L, 2027))
                .thenReturn(Optional.of(balance));
        when(leaveRequestRepository.save(any(LeaveRequest.class))).thenAnswer(inv -> {
            LeaveRequest saved = inv.getArgument(0);
            saved.setId(55L);
            return saved;
        });

        LeaveRequestResponse response = service.applyForLeave(new ApplyLeaveRequest(1L, start, end, "Family trip"));

        assertThat(response.id()).isEqualTo(55L);
        assertThat(response.days()).isEqualTo(3);
        assertThat(response.status()).isEqualTo(LeaveStatus.PENDING);
    }

    @Test
    void applyForLeaveRejectsPastStartDateAndReversedDates() {
        when(currentUserService.getCurrentEmployeeId()).thenReturn(10L);
        when(employeeRepository.findById(10L)).thenReturn(Optional.of(activeEmployee(10L)));

        // Past start date (2027-01-31 < 2027-02-01)
        assertThatThrownBy(() -> service.applyForLeave(new ApplyLeaveRequest(
                1L, LocalDate.of(2027, 1, 31), LocalDate.of(2027, 2, 2), "Late")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("past");

        // End date before start date
        assertThatThrownBy(() -> service.applyForLeave(new ApplyLeaveRequest(
                1L, LocalDate.of(2027, 2, 10), LocalDate.of(2027, 2, 8), "Reversed")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("End date");
    }

    @Test
    void applyForLeaveRejectsZeroWorkingDays() {
        LocalDate sat = LocalDate.of(2027, 2, 6);
        LocalDate sun = LocalDate.of(2027, 2, 7);
        when(currentUserService.getCurrentEmployeeId()).thenReturn(10L);
        when(employeeRepository.findById(10L)).thenReturn(Optional.of(activeEmployee(10L)));
        when(leaveTypeRepository.findById(1L)).thenReturn(Optional.of(leaveType(1L, "Casual", 6)));
        when(workingDaysCalculator.countWorkingDays(sat, sun)).thenReturn(0);

        assertThatThrownBy(() -> service.applyForLeave(new ApplyLeaveRequest(1L, sat, sun, "Weekend")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("no working days");
    }

    @Test
    void applyForLeaveRejectsOverlappingRequest() {
        LocalDate start = LocalDate.of(2027, 2, 8);
        LocalDate end = LocalDate.of(2027, 2, 10);

        when(currentUserService.getCurrentEmployeeId()).thenReturn(10L);
        when(employeeRepository.findById(10L)).thenReturn(Optional.of(activeEmployee(10L)));
        when(leaveTypeRepository.findById(1L)).thenReturn(Optional.of(leaveType(1L, "Annual", 12)));
        when(workingDaysCalculator.countWorkingDays(start, end)).thenReturn(3);
        when(leaveRequestRepository.existsOverlappingRequest(eq(10L), any(), eq(start), eq(end))).thenReturn(true);

        assertThatThrownBy(() -> service.applyForLeave(new ApplyLeaveRequest(1L, start, end, "Overlap")))
                .isInstanceOf(InvalidStateException.class)
                .hasMessageContaining("overlap");
    }

    @Test
    void applyForLeaveRejectsInsufficientBalance() {
        Employee emp = activeEmployee(10L);
        LeaveType annual = leaveType(1L, "Annual", 12);
        LeaveBalance balance = LeaveBalance.builder()
                .id(100L).employee(emp).leaveType(annual).year(2027).allocated(5).used(3).build(); // remaining = 2
        LocalDate start = LocalDate.of(2027, 2, 8);
        LocalDate end = LocalDate.of(2027, 2, 10);

        when(currentUserService.getCurrentEmployeeId()).thenReturn(10L);
        when(employeeRepository.findById(10L)).thenReturn(Optional.of(emp));
        when(leaveTypeRepository.findById(1L)).thenReturn(Optional.of(annual));
        when(workingDaysCalculator.countWorkingDays(start, end)).thenReturn(3);
        when(leaveRequestRepository.existsOverlappingRequest(eq(10L), any(), eq(start), eq(end))).thenReturn(false);
        when(leaveBalanceRepository.findByEmployee_EmployeeIdAndLeaveType_IdAndYear(10L, 1L, 2027))
                .thenReturn(Optional.of(balance));

        assertThatThrownBy(() -> service.applyForLeave(new ApplyLeaveRequest(1L, start, end, "Too many days")))
                .isInstanceOf(InsufficientBalanceException.class)
                .hasMessageContaining("only 2 remaining");
    }

    @Test
    void cancelMyLeaveRequestOnlyAllowsOwnerWhilePending() {
        Employee owner = activeEmployee(10L);
        LeaveRequest pending = LeaveRequest.builder()
                .id(77L).employee(owner).leaveType(leaveType(1L, "Annual", 12))
                .startDate(LocalDate.of(2027, 2, 8)).endDate(LocalDate.of(2027, 2, 9)).days(2)
                .reason("Trip").status(LeaveStatus.PENDING).build();

        // Wrong owner -> AccessDeniedException
        when(currentUserService.getCurrentEmployeeId()).thenReturn(99L);
        when(leaveRequestRepository.findWithDetailsById(77L)).thenReturn(Optional.of(pending));
        assertThatThrownBy(() -> service.cancelMyLeaveRequest(77L))
                .isInstanceOf(AccessDeniedException.class);

        // Correct owner while PENDING -> succeeds
        when(currentUserService.getCurrentEmployeeId()).thenReturn(10L);
        when(leaveRequestRepository.save(any(LeaveRequest.class))).thenAnswer(inv -> inv.getArgument(0));
        LeaveRequestResponse cancelled = service.cancelMyLeaveRequest(77L);
        assertThat(cancelled.status()).isEqualTo(LeaveStatus.CANCELLED);

        // Cancelling again (already CANCELLED) -> InvalidStateException
        assertThatThrownBy(() -> service.cancelMyLeaveRequest(77L))
                .isInstanceOf(InvalidStateException.class);
    }

    @Test
    void approveLeaveRequestAtomicallyDeductsBalanceAndRecordsReviewer() {
        Employee emp = activeEmployee(10L);
        LeaveType annual = leaveType(1L, "Annual", 12);
        LeaveRequest pending = LeaveRequest.builder()
                .id(80L).employee(emp).leaveType(annual)
                .startDate(LocalDate.of(2027, 2, 8)).endDate(LocalDate.of(2027, 2, 10)).days(3)
                .reason("Vacation").status(LeaveStatus.PENDING).build();
        LeaveBalance balance = LeaveBalance.builder()
                .id(100L).employee(emp).leaveType(annual).year(2027).allocated(10).used(2).build();
        CustomUserDetails hrReviewer = new CustomUserDetails(
                1L, "hr@company.com", "hash", Role.HR, true, false, null
        );
        UserAccount hrAccount = UserAccount.builder().id(1L).email("hr@company.com").role(Role.HR).build();

        when(currentUserService.getCurrentUser()).thenReturn(hrReviewer);
        when(leaveRequestRepository.findWithDetailsById(80L)).thenReturn(Optional.of(pending));
        when(leaveBalanceRepository.findByEmployee_EmployeeIdAndLeaveType_IdAndYear(10L, 1L, 2027))
                .thenReturn(Optional.of(balance));
        when(userAccountRepository.findById(1L)).thenReturn(Optional.of(hrAccount));
        when(leaveRequestRepository.save(any(LeaveRequest.class))).thenAnswer(inv -> inv.getArgument(0));

        LeaveRequestResponse approved = service.approveLeaveRequest(80L, "Enjoy your break");

        assertThat(approved.status()).isEqualTo(LeaveStatus.APPROVED);
        assertThat(approved.reviewedByEmail()).isEqualTo("hr@company.com");
        assertThat(approved.reviewerComment()).isEqualTo("Enjoy your break");
        assertThat(balance.getUsed()).isEqualTo(5);
        assertThat(balance.getRemaining()).isEqualTo(5);
        verify(leaveBalanceRepository).save(balance);
    }

    @Test
    void hrUserCannotApproveOrRejectTheirOwnLeaveRequest() {
        Employee hrAsEmployee = activeEmployee(10L);
        LeaveRequest ownRequest = LeaveRequest.builder()
                .id(81L).employee(hrAsEmployee).leaveType(leaveType(1L, "Annual", 12))
                .startDate(LocalDate.of(2027, 2, 8)).endDate(LocalDate.of(2027, 2, 9)).days(2)
                .reason("Self").status(LeaveStatus.PENDING).build();
        CustomUserDetails selfHr = new CustomUserDetails(
                5L, "hr.emp@company.com", "hash", Role.HR, true, false, 10L
        );

        when(currentUserService.getCurrentUser()).thenReturn(selfHr);
        when(leaveRequestRepository.findWithDetailsById(81L)).thenReturn(Optional.of(ownRequest));

        assertThatThrownBy(() -> service.approveLeaveRequest(81L, "Self-approve"))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("own leave request");

        assertThatThrownBy(() -> service.rejectLeaveRequest(81L, "Self-reject"))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("own leave request");
    }

    @Test
    void rejectLeaveRequestRequiresCommentAndDoesNotDeductBalance() {
        Employee emp = activeEmployee(10L);
        LeaveRequest pending = LeaveRequest.builder()
                .id(82L).employee(emp).leaveType(leaveType(1L, "Annual", 12))
                .startDate(LocalDate.of(2027, 2, 8)).endDate(LocalDate.of(2027, 2, 9)).days(2)
                .reason("Break").status(LeaveStatus.PENDING).build();
        CustomUserDetails hrReviewer = new CustomUserDetails(
                1L, "hr@company.com", "hash", Role.HR, true, false, null
        );
        UserAccount hrAccount = UserAccount.builder().id(1L).email("hr@company.com").role(Role.HR).build();

        when(currentUserService.getCurrentUser()).thenReturn(hrReviewer);
        when(leaveRequestRepository.findWithDetailsById(82L)).thenReturn(Optional.of(pending));

        assertThatThrownBy(() -> service.rejectLeaveRequest(82L, "   "))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("comment is mandatory");

        when(userAccountRepository.findById(1L)).thenReturn(Optional.of(hrAccount));
        when(leaveRequestRepository.save(any(LeaveRequest.class))).thenAnswer(inv -> inv.getArgument(0));

        LeaveRequestResponse rejected = service.rejectLeaveRequest(82L, "Critical release week");
        assertThat(rejected.status()).isEqualTo(LeaveStatus.REJECTED);
        assertThat(rejected.reviewerComment()).isEqualTo("Critical release week");
        verifyNoInteractions(leaveBalanceRepository);
    }

    @Test
    void cancelAllPendingRequestsForEmployeeCancelsAllPendingRows() {
        LeaveRequest r1 = LeaveRequest.builder().id(1L).status(LeaveStatus.PENDING).build();
        LeaveRequest r2 = LeaveRequest.builder().id(2L).status(LeaveStatus.PENDING).build();
        when(leaveRequestRepository.findByEmployee_EmployeeIdAndStatus(10L, LeaveStatus.PENDING))
                .thenReturn(List.of(r1, r2));

        int count = service.cancelAllPendingRequestsForEmployee(10L);

        assertThat(count).isEqualTo(2);
        assertThat(r1.getStatus()).isEqualTo(LeaveStatus.CANCELLED);
        assertThat(r2.getStatus()).isEqualTo(LeaveStatus.CANCELLED);
        verify(leaveRequestRepository).saveAll(List.of(r1, r2));
    }

    private Employee activeEmployee(Long id) {
        return Employee.builder()
                .employeeId(id).employeeCode(100 + id.intValue())
                .firstName("Aarav").lastName("Sharma").email("aarav@company.com")
                .phoneNo("9876543210").department("Engineering").designation("Developer")
                .salary(new BigDecimal("80000.00")).joiningDate(LocalDate.of(2025, 1, 1))
                .status(EmployeeStatus.ACTIVE).build();
    }

    private LeaveType leaveType(Long id, String name, int quota) {
        return LeaveType.builder().id(id).name(name).yearlyQuota(quota).carryForward(false).build();
    }
}
