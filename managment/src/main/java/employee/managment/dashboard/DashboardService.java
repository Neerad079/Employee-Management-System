package employee.managment.dashboard;

import employee.managment.audit.AuditService;
import employee.managment.audit.dto.AuditLogResponse;
import employee.managment.auth.CustomUserDetails;
import employee.managment.common.TaskStatus;
import employee.managment.dashboard.dto.EmployeeDashboardSummary;
import employee.managment.dashboard.dto.HrDashboardSummary;
import employee.managment.employee.EmployeeMapper;
import employee.managment.employee.EmployeeRepository;
import employee.managment.employee.EmployeeStatus;
import employee.managment.employee.dto.EmployeeResponse;
import employee.managment.leave.HolidayRepository;
import employee.managment.leave.LeaveBalanceRepository;
import employee.managment.leave.LeaveMapper;
import employee.managment.leave.LeaveRequestRepository;
import employee.managment.leave.LeaveStatus;
import employee.managment.leave.dto.HolidayResponse;
import employee.managment.leave.dto.LeaveBalanceResponse;
import employee.managment.onboarding.OnboardingTaskRepository;
import employee.managment.separation.SeparationRequest;
import employee.managment.separation.SeparationRequestRepository;
import employee.managment.separation.SeparationStatus;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

@Service
@Transactional(readOnly = true)
public class DashboardService {

    private static final Set<SeparationStatus> OPEN_SEPARATION_STATUSES = EnumSet.of(
            SeparationStatus.SUBMITTED,
            SeparationStatus.ACCEPTED,
            SeparationStatus.IN_CLEARANCE
    );

    private final EmployeeRepository employeeRepository;
    private final LeaveRequestRepository leaveRequestRepository;
    private final LeaveBalanceRepository leaveBalanceRepository;
    private final HolidayRepository holidayRepository;
    private final OnboardingTaskRepository onboardingTaskRepository;
    private final SeparationRequestRepository separationRequestRepository;
    private final AuditService auditService;
    private final Clock clock;

    @Autowired
    public DashboardService(
            EmployeeRepository employeeRepository,
            LeaveRequestRepository leaveRequestRepository,
            LeaveBalanceRepository leaveBalanceRepository,
            HolidayRepository holidayRepository,
            OnboardingTaskRepository onboardingTaskRepository,
            SeparationRequestRepository separationRequestRepository,
            AuditService auditService) {
        this(employeeRepository, leaveRequestRepository, leaveBalanceRepository,
                holidayRepository, onboardingTaskRepository, separationRequestRepository,
                auditService, Clock.systemDefaultZone());
    }

    DashboardService(
            EmployeeRepository employeeRepository,
            LeaveRequestRepository leaveRequestRepository,
            LeaveBalanceRepository leaveBalanceRepository,
            HolidayRepository holidayRepository,
            OnboardingTaskRepository onboardingTaskRepository,
            SeparationRequestRepository separationRequestRepository,
            AuditService auditService,
            Clock clock) {
        this.employeeRepository = employeeRepository;
        this.leaveRequestRepository = leaveRequestRepository;
        this.leaveBalanceRepository = leaveBalanceRepository;
        this.holidayRepository = holidayRepository;
        this.onboardingTaskRepository = onboardingTaskRepository;
        this.separationRequestRepository = separationRequestRepository;
        this.auditService = auditService;
        this.clock = clock;
    }

    @PreAuthorize("hasRole('HR')")
    public HrDashboardSummary getHrDashboard() {
        long active = employeeRepository.countByStatus(EmployeeStatus.ACTIVE);
        long onboarding = employeeRepository.countByStatus(EmployeeStatus.ONBOARDING);
        long notice = employeeRepository.countByStatus(EmployeeStatus.NOTICE_PERIOD);
        long exited = employeeRepository.countByStatus(EmployeeStatus.EXITED);
        long total = active + onboarding + notice + exited;

        long pendingLeaves = leaveRequestRepository.countByStatus(LeaveStatus.PENDING);
        long openSeparations = separationRequestRepository.countByStatusIn(OPEN_SEPARATION_STATUSES);

        List<HolidayResponse> upcomingHolidays = findUpcomingHolidays();
        List<AuditLogResponse> recentAuditLogs = auditService.getRecentLogs();

        return new HrDashboardSummary(
                total,
                active,
                onboarding,
                notice,
                exited,
                pendingLeaves,
                openSeparations,
                upcomingHolidays,
                recentAuditLogs
        );
    }

    @PreAuthorize("hasRole('EMPLOYEE')")
    public EmployeeDashboardSummary getEmployeeDashboard() {
        List<HolidayResponse> upcomingHolidays = findUpcomingHolidays();
        Long employeeId = resolveCurrentEmployeeIdOrNull();
        if (employeeId == null) {
            return new EmployeeDashboardSummary(
                    null,
                    List.of(),
                    0L,
                    0L,
                    0L,
                    false,
                    null,
                    upcomingHolidays
            );
        }

        EmployeeResponse profile = employeeRepository.findWithManagerByEmployeeId(employeeId)
                .map(EmployeeMapper::toResponse)
                .orElse(null);

        int currentYear = LocalDate.now(clock).getYear();
        List<LeaveBalanceResponse> leaveBalances = leaveBalanceRepository
                .findByEmployee_EmployeeIdAndYearOrderByLeaveType_NameAsc(employeeId, currentYear)
                .stream()
                .map(LeaveMapper::toLeaveBalanceResponse)
                .toList();

        long pendingLeaveRequests = leaveRequestRepository
                .countByEmployee_EmployeeIdAndStatus(employeeId, LeaveStatus.PENDING);
        long onboardingTotalTasks = onboardingTaskRepository.countByEmployee_EmployeeId(employeeId);
        long onboardingVerifiedTasks = onboardingTaskRepository
                .countByEmployee_EmployeeIdAndStatus(employeeId, TaskStatus.VERIFIED);

        Optional<SeparationRequest> openSeparation = separationRequestRepository
                .findByEmployee_EmployeeIdOrderByCreatedAtDesc(employeeId)
                .stream()
                .filter(req -> req.getStatus().isOpen())
                .findFirst();

        return new EmployeeDashboardSummary(
                profile,
                leaveBalances,
                pendingLeaveRequests,
                onboardingTotalTasks,
                onboardingVerifiedTasks,
                openSeparation.isPresent(),
                openSeparation.map(SeparationRequest::getStatus).orElse(null),
                upcomingHolidays
        );
    }

    private List<HolidayResponse> findUpcomingHolidays() {
        LocalDate today = LocalDate.now(clock);
        return holidayRepository.findTop5ByHolidayDateGreaterThanEqualOrderByHolidayDateAsc(today)
                .stream()
                .map(LeaveMapper::toHolidayResponse)
                .toList();
    }

    private Long resolveCurrentEmployeeIdOrNull() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof CustomUserDetails customUser) {
            return customUser.getEmployeeId();
        }
        return null;
    }
}
