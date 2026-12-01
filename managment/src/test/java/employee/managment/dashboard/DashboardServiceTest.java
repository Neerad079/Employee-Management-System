package employee.managment.dashboard;

import employee.managment.audit.AuditAction;
import employee.managment.audit.AuditService;
import employee.managment.audit.dto.AuditLogResponse;
import employee.managment.auth.CustomUserDetails;
import employee.managment.auth.Role;
import employee.managment.common.TaskStatus;
import employee.managment.dashboard.dto.EmployeeDashboardSummary;
import employee.managment.dashboard.dto.HrDashboardSummary;
import employee.managment.employee.Employee;
import employee.managment.employee.EmployeeRepository;
import employee.managment.employee.EmployeeStatus;
import employee.managment.leave.Holiday;
import employee.managment.leave.HolidayRepository;
import employee.managment.leave.LeaveBalance;
import employee.managment.leave.LeaveBalanceRepository;
import employee.managment.leave.LeaveRequestRepository;
import employee.managment.leave.LeaveStatus;
import employee.managment.leave.LeaveType;
import employee.managment.onboarding.OnboardingTaskRepository;
import employee.managment.separation.SeparationRequest;
import employee.managment.separation.SeparationRequestRepository;
import employee.managment.separation.SeparationStatus;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anySet;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DashboardServiceTest {

    @Mock private EmployeeRepository employeeRepository;
    @Mock private LeaveRequestRepository leaveRequestRepository;
    @Mock private LeaveBalanceRepository leaveBalanceRepository;
    @Mock private HolidayRepository holidayRepository;
    @Mock private OnboardingTaskRepository onboardingTaskRepository;
    @Mock private SeparationRequestRepository separationRequestRepository;
    @Mock private AuditService auditService;

    private DashboardService dashboardService;

    private final Clock fixedClock = Clock.fixed(Instant.parse("2027-02-01T09:00:00Z"), ZoneOffset.UTC);

    @BeforeEach
    void setUp() {
        dashboardService = new DashboardService(
                employeeRepository, leaveRequestRepository, leaveBalanceRepository,
                holidayRepository, onboardingTaskRepository, separationRequestRepository,
                auditService, fixedClock
        );
        SecurityContextHolder.clearContext();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void getHrDashboardAggregatesHeadcountLeavesSeparationsHolidaysAndAuditLogs() {
        when(employeeRepository.countByStatus(EmployeeStatus.ACTIVE)).thenReturn(8L);
        when(employeeRepository.countByStatus(EmployeeStatus.ONBOARDING)).thenReturn(2L);
        when(employeeRepository.countByStatus(EmployeeStatus.NOTICE_PERIOD)).thenReturn(1L);
        when(employeeRepository.countByStatus(EmployeeStatus.EXITED)).thenReturn(3L);
        when(leaveRequestRepository.countByStatus(LeaveStatus.PENDING)).thenReturn(4L);
        when(separationRequestRepository.countByStatusIn(anySet())).thenReturn(1L);
        when(holidayRepository.findTop5ByHolidayDateGreaterThanEqualOrderByHolidayDateAsc(LocalDate.of(2027, 2, 1)))
                .thenReturn(List.of(Holiday.builder().id(1L).holidayDate(LocalDate.of(2027, 3, 25)).name("Spring Break").build()));
        when(auditService.getRecentLogs()).thenReturn(List.of(new AuditLogResponse(
                10L, 1L, "hr@company.com", AuditAction.EMPLOYEE_CREATED, "Employee Created",
                "EMPLOYEE", 20L, "Created", LocalDateTime.of(2027, 2, 1, 8, 30)
        )));

        HrDashboardSummary summary = dashboardService.getHrDashboard();

        assertThat(summary.totalEmployees()).isEqualTo(14L);
        assertThat(summary.activeEmployees()).isEqualTo(8L);
        assertThat(summary.onboardingEmployees()).isEqualTo(2L);
        assertThat(summary.noticePeriodEmployees()).isEqualTo(1L);
        assertThat(summary.exitedEmployees()).isEqualTo(3L);
        assertThat(summary.pendingLeaveRequests()).isEqualTo(4L);
        assertThat(summary.openSeparations()).isEqualTo(1L);
        assertThat(summary.upcomingHolidays()).hasSize(1);
        assertThat(summary.recentAuditLogs()).hasSize(1);
    }

    @Test
    void getEmployeeDashboardHandlesLinkedEmployeeAndUnlinkedMockUserSafely() {
        // Case 1: mock user without CustomUserDetails / employeeId -> graceful empty summary
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                "mock@company.com", "pw", List.of(new SimpleGrantedAuthority("ROLE_EMPLOYEE"))
        ));
        when(holidayRepository.findTop5ByHolidayDateGreaterThanEqualOrderByHolidayDateAsc(LocalDate.of(2027, 2, 1)))
                .thenReturn(List.of());

        EmployeeDashboardSummary unlinked = dashboardService.getEmployeeDashboard();
        assertThat(unlinked.profile()).isNull();
        assertThat(unlinked.leaveBalances()).isEmpty();
        assertThat(unlinked.hasOpenSeparation()).isFalse();

        // Case 2: real CustomUserDetails linked to employeeId 10L
        CustomUserDetails principal = new CustomUserDetails(
                5L, "aarav@company.com", "hash", Role.EMPLOYEE, true, false, 10L
        );
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, "hash", principal.getAuthorities())
        );

        Employee emp = Employee.builder()
                .employeeId(10L).employeeCode(201).firstName("Aarav").lastName("Mehta")
                .email("aarav@company.com").phoneNo("9876543210").department("Engineering")
                .designation("Developer").salary(new BigDecimal("85000.00"))
                .joiningDate(LocalDate.of(2025, 1, 10)).status(EmployeeStatus.NOTICE_PERIOD)
                .build();
        LeaveType annual = LeaveType.builder().id(1L).name("Annual").yearlyQuota(12).carryForward(false).build();
        LeaveBalance bal = LeaveBalance.builder().id(3L).employee(emp).leaveType(annual).year(2027).allocated(12).used(4).build();
        SeparationRequest sep = SeparationRequest.builder()
                .id(77L).employee(emp).reason("Relocation").requestedLastDay(LocalDate.of(2027, 3, 1))
                .status(SeparationStatus.IN_CLEARANCE).build();

        when(employeeRepository.findWithManagerByEmployeeId(10L)).thenReturn(Optional.of(emp));
        when(leaveBalanceRepository.findByEmployee_EmployeeIdAndYearOrderByLeaveType_NameAsc(10L, 2027))
                .thenReturn(List.of(bal));
        when(leaveRequestRepository.countByEmployee_EmployeeIdAndStatus(10L, LeaveStatus.PENDING)).thenReturn(1L);
        when(onboardingTaskRepository.countByEmployee_EmployeeId(10L)).thenReturn(4L);
        when(onboardingTaskRepository.countByEmployee_EmployeeIdAndStatus(10L, TaskStatus.VERIFIED)).thenReturn(4L);
        when(separationRequestRepository.findByEmployee_EmployeeIdOrderByCreatedAtDesc(10L))
                .thenReturn(List.of(sep));

        EmployeeDashboardSummary linked = dashboardService.getEmployeeDashboard();
        assertThat(linked.profile()).isNotNull();
        assertThat(linked.profile().email()).isEqualTo("aarav@company.com");
        assertThat(linked.leaveBalances()).hasSize(1);
        assertThat(linked.leaveBalances().get(0).remaining()).isEqualTo(8);
        assertThat(linked.pendingLeaveRequests()).isEqualTo(1L);
        assertThat(linked.onboardingTotalTasks()).isEqualTo(4L);
        assertThat(linked.onboardingVerifiedTasks()).isEqualTo(4L);
        assertThat(linked.hasOpenSeparation()).isTrue();
        assertThat(linked.openSeparationStatus()).isEqualTo(SeparationStatus.IN_CLEARANCE);
    }
}
