package employee.managment.leave;

import employee.managment.audit.AuditAction;
import employee.managment.audit.AuditService;
import employee.managment.auth.CurrentUserService;
import employee.managment.auth.CustomUserDetails;
import employee.managment.auth.UserAccount;
import employee.managment.auth.UserAccountRepository;
import employee.managment.common.exception.InsufficientBalanceException;
import employee.managment.common.exception.InvalidStateException;
import employee.managment.common.exception.ResourceNotFoundException;
import employee.managment.employee.Employee;
import employee.managment.employee.EmployeeRepository;
import employee.managment.employee.EmployeeStatus;
import employee.managment.leave.dto.ApplyLeaveRequest;
import employee.managment.leave.dto.LeaveRequestResponse;
import employee.managment.notification.NotificationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

@Service
@Transactional(readOnly = true)
public class LeaveRequestService {

    private static final Set<LeaveStatus> BLOCKING_STATUSES =
            EnumSet.of(LeaveStatus.PENDING, LeaveStatus.APPROVED);

    private final LeaveRequestRepository leaveRequestRepository;
    private final LeaveBalanceRepository leaveBalanceRepository;
    private final LeaveTypeRepository leaveTypeRepository;
    private final EmployeeRepository employeeRepository;
    private final UserAccountRepository userAccountRepository;
    private final WorkingDaysCalculator workingDaysCalculator;
    private final CurrentUserService currentUserService;
    private final AuditService auditService;
    private final NotificationService notificationService;
    private final Clock clock;

    @Autowired
    public LeaveRequestService(
            LeaveRequestRepository leaveRequestRepository,
            LeaveBalanceRepository leaveBalanceRepository,
            LeaveTypeRepository leaveTypeRepository,
            EmployeeRepository employeeRepository,
            UserAccountRepository userAccountRepository,
            WorkingDaysCalculator workingDaysCalculator,
            CurrentUserService currentUserService,
            AuditService auditService,
            NotificationService notificationService) {
        this(leaveRequestRepository, leaveBalanceRepository, leaveTypeRepository,
                employeeRepository, userAccountRepository, workingDaysCalculator,
                currentUserService, auditService, notificationService, Clock.systemDefaultZone());
    }

    LeaveRequestService(
            LeaveRequestRepository leaveRequestRepository,
            LeaveBalanceRepository leaveBalanceRepository,
            LeaveTypeRepository leaveTypeRepository,
            EmployeeRepository employeeRepository,
            UserAccountRepository userAccountRepository,
            WorkingDaysCalculator workingDaysCalculator,
            CurrentUserService currentUserService,
            AuditService auditService,
            NotificationService notificationService,
            Clock clock) {
        this.leaveRequestRepository = leaveRequestRepository;
        this.leaveBalanceRepository = leaveBalanceRepository;
        this.leaveTypeRepository = leaveTypeRepository;
        this.employeeRepository = employeeRepository;
        this.userAccountRepository = userAccountRepository;
        this.workingDaysCalculator = workingDaysCalculator;
        this.currentUserService = currentUserService;
        this.auditService = auditService;
        this.notificationService = notificationService;
        this.clock = clock;
    }

    @PreAuthorize("hasRole('EMPLOYEE')")
    public List<LeaveRequestResponse> getMyLeaveRequests() {
        Long employeeId = currentUserService.getCurrentEmployeeId();
        return leaveRequestRepository.findByEmployee_EmployeeIdOrderByCreatedAtDesc(employeeId)
                .stream()
                .map(LeaveMapper::toLeaveRequestResponse)
                .toList();
    }

    @PreAuthorize("hasRole('HR')")
    public List<LeaveRequestResponse> getPendingRequests() {
        return leaveRequestRepository.findByStatusOrderByCreatedAtAsc(LeaveStatus.PENDING)
                .stream()
                .map(LeaveMapper::toLeaveRequestResponse)
                .toList();
    }

    @PreAuthorize("hasRole('HR')")
    public List<LeaveRequestResponse> getRequests(LeaveStatus status) {
        List<LeaveRequest> list = status == null
                ? leaveRequestRepository.findAllByOrderByCreatedAtDesc()
                : leaveRequestRepository.findByStatusOrderByCreatedAtAsc(status);
        return list.stream()
                .map(LeaveMapper::toLeaveRequestResponse)
                .toList();
    }

    @Transactional
    @PreAuthorize("hasRole('EMPLOYEE')")
    public LeaveRequestResponse applyForLeave(ApplyLeaveRequest request) {
        Long employeeId = currentUserService.getCurrentEmployeeId();
        Employee employee = employeeRepository.findById(employeeId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee profile not found"));

        if (employee.getStatus() == EmployeeStatus.EXITED) {
            throw new InvalidStateException("Exited employees cannot apply for leave");
        }

        LocalDate today = LocalDate.now(clock);
        LocalDate start = request.startDate();
        LocalDate end = request.endDate();

        if (end.isBefore(start)) {
            throw new IllegalArgumentException("End date must be on or after start date");
        }
        if (start.isBefore(today)) {
            throw new IllegalArgumentException("Start date cannot be in the past");
        }
        if (start.getYear() != end.getYear()) {
            throw new IllegalArgumentException("Leave requests cannot span across calendar years; please submit separate requests per year");
        }

        LeaveType leaveType = leaveTypeRepository.findById(request.leaveTypeId())
                .orElseThrow(() -> new ResourceNotFoundException("Leave type with id " + request.leaveTypeId() + " not found"));

        int workingDays = workingDaysCalculator.countWorkingDays(start, end);
        if (workingDays <= 0) {
            throw new IllegalArgumentException("Selected date range contains no working days");
        }

        boolean overlaps = leaveRequestRepository.existsOverlappingRequest(
                employeeId, BLOCKING_STATUSES, start, end);
        if (overlaps) {
            throw new InvalidStateException("Leave dates overlap with an existing pending or approved leave request");
        }

        int leaveYear = start.getYear();
        LeaveBalance balance = leaveBalanceRepository
                .findByEmployee_EmployeeIdAndLeaveType_IdAndYear(employeeId, leaveType.getId(), leaveYear)
                .orElseThrow(() -> new InsufficientBalanceException(
                        "No " + leaveType.getName() + " balance allocated for year " + leaveYear
                ));

        if (workingDays > balance.getRemaining()) {
            throw new InsufficientBalanceException(
                    "Requested " + workingDays + " working day(s), but only " + balance.getRemaining()
                            + " remaining for " + leaveType.getName() + " in " + leaveYear
            );
        }

        LeaveRequest entity = LeaveRequest.builder()
                .employee(employee)
                .leaveType(leaveType)
                .startDate(start)
                .endDate(end)
                .days(workingDays)
                .reason(request.reason().trim())
                .status(LeaveStatus.PENDING)
                .build();

        LeaveRequest saved = leaveRequestRepository.save(entity);
        return LeaveMapper.toLeaveRequestResponse(saved);
    }

    @Transactional
    @PreAuthorize("hasRole('EMPLOYEE')")
    public LeaveRequestResponse cancelMyLeaveRequest(Long requestId) {
        Long myEmployeeId = currentUserService.getCurrentEmployeeId();
        LeaveRequest leaveRequest = leaveRequestRepository.findWithDetailsById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave request with id " + requestId + " not found"));

        if (!leaveRequest.getEmployee().getEmployeeId().equals(myEmployeeId)) {
            throw new AccessDeniedException("You can only cancel your own leave requests");
        }

        if (!leaveRequest.getStatus().canTransitionTo(LeaveStatus.CANCELLED)) {
            throw new InvalidStateException(
                    "Cannot cancel leave request in status " + leaveRequest.getStatus()
            );
        }

        leaveRequest.setStatus(LeaveStatus.CANCELLED);
        LeaveRequest saved = leaveRequestRepository.save(leaveRequest);
        auditService.record(
                AuditAction.LEAVE_CANCELLED,
                "LEAVE_REQUEST",
                saved.getId(),
                "Employee cancelled " + saved.getLeaveType().getName()
                        + " leave (" + saved.getStartDate() + " to " + saved.getEndDate() + ")"
        );
        return LeaveMapper.toLeaveRequestResponse(saved);
    }

    /**
     * Approves a pending leave request and deducts the leave balance atomically
     * inside a single @Transactional boundary.
     */
    @Transactional
    @PreAuthorize("hasRole('HR')")
    public LeaveRequestResponse approveLeaveRequest(Long requestId, String comment) {
        CustomUserDetails reviewer = currentUserService.getCurrentUser();
        LeaveRequest leaveRequest = leaveRequestRepository.findWithDetailsById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave request with id " + requestId + " not found"));

        ensureNotSelfReview(reviewer, leaveRequest);

        if (!leaveRequest.getStatus().canTransitionTo(LeaveStatus.APPROVED)) {
            throw new InvalidStateException(
                    "Cannot approve leave request in status " + leaveRequest.getStatus()
            );
        }

        int leaveYear = leaveRequest.getStartDate().getYear();
        LeaveBalance balance = leaveBalanceRepository
                .findByEmployee_EmployeeIdAndLeaveType_IdAndYear(
                        leaveRequest.getEmployee().getEmployeeId(),
                        leaveRequest.getLeaveType().getId(),
                        leaveYear)
                .orElseThrow(() -> new InsufficientBalanceException(
                        "No leave balance allocated for " + leaveRequest.getLeaveType().getName() + " in " + leaveYear
                ));

        if (leaveRequest.getDays() > balance.getRemaining()) {
            throw new InsufficientBalanceException(
                    "Insufficient remaining balance (" + balance.getRemaining()
                            + " days) to approve " + leaveRequest.getDays() + " working day(s)"
            );
        }

        UserAccount reviewerAccount = userAccountRepository.findById(reviewer.getUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Reviewer account not found"));

        // Atomic balance deduction + approval
        balance.setUsed(balance.getUsed() + leaveRequest.getDays());
        leaveBalanceRepository.save(balance);

        leaveRequest.setStatus(LeaveStatus.APPROVED);
        leaveRequest.setReviewedBy(reviewerAccount);
        leaveRequest.setReviewerComment(trimToNull(comment));
        leaveRequest.setReviewedAt(LocalDateTime.now(clock));

        LeaveRequest saved = leaveRequestRepository.save(leaveRequest);
        auditService.record(
                AuditAction.LEAVE_APPROVED,
                "LEAVE_REQUEST",
                saved.getId(),
                "Approved " + saved.getDays() + " day(s) of " + saved.getLeaveType().getName()
                        + " for " + saved.getEmployee().getEmail()
        );
        notificationService.sendLeaveDecisionEmail(
                saved.getEmployee().getEmail(),
                saved.getEmployee().getFullName(),
                saved.getLeaveType().getName(),
                saved.getStartDate(),
                saved.getEndDate(),
                LeaveStatus.APPROVED,
                saved.getReviewerComment()
        );
        return LeaveMapper.toLeaveRequestResponse(saved);
    }

    @Transactional
    @PreAuthorize("hasRole('HR')")
    public LeaveRequestResponse rejectLeaveRequest(Long requestId, String comment) {
        CustomUserDetails reviewer = currentUserService.getCurrentUser();
        LeaveRequest leaveRequest = leaveRequestRepository.findWithDetailsById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave request with id " + requestId + " not found"));

        ensureNotSelfReview(reviewer, leaveRequest);

        if (!leaveRequest.getStatus().canTransitionTo(LeaveStatus.REJECTED)) {
            throw new InvalidStateException(
                    "Cannot reject leave request in status " + leaveRequest.getStatus()
            );
        }

        if (comment == null || comment.isBlank()) {
            throw new IllegalArgumentException("A comment is mandatory when rejecting a leave request");
        }

        UserAccount reviewerAccount = userAccountRepository.findById(reviewer.getUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Reviewer account not found"));

        leaveRequest.setStatus(LeaveStatus.REJECTED);
        leaveRequest.setReviewedBy(reviewerAccount);
        leaveRequest.setReviewerComment(comment.trim());
        leaveRequest.setReviewedAt(LocalDateTime.now(clock));

        LeaveRequest saved = leaveRequestRepository.save(leaveRequest);
        auditService.record(
                AuditAction.LEAVE_REJECTED,
                "LEAVE_REQUEST",
                saved.getId(),
                "Rejected " + saved.getLeaveType().getName()
                        + " for " + saved.getEmployee().getEmail() + ": " + saved.getReviewerComment()
        );
        notificationService.sendLeaveDecisionEmail(
                saved.getEmployee().getEmail(),
                saved.getEmployee().getFullName(),
                saved.getLeaveType().getName(),
                saved.getStartDate(),
                saved.getEndDate(),
                LeaveStatus.REJECTED,
                saved.getReviewerComment()
        );
        return LeaveMapper.toLeaveRequestResponse(saved);
    }

    /**
     * Cancels all PENDING leave requests for an employee (invoked when offboarding completes).
     */
    @Transactional
    @PreAuthorize("hasRole('HR')")
    public int cancelAllPendingRequestsForEmployee(Long employeeId) {
        List<LeaveRequest> pending = leaveRequestRepository
                .findByEmployee_EmployeeIdAndStatus(employeeId, LeaveStatus.PENDING);
        for (LeaveRequest req : pending) {
            req.setStatus(LeaveStatus.CANCELLED);
        }
        if (!pending.isEmpty()) {
            leaveRequestRepository.saveAll(pending);
        }
        return pending.size();
    }

    private void ensureNotSelfReview(CustomUserDetails reviewer, LeaveRequest leaveRequest) {
        Long reviewerEmployeeId = reviewer.getEmployeeId();
        Long requesterEmployeeId = leaveRequest.getEmployee().getEmployeeId();
        if (reviewerEmployeeId != null && reviewerEmployeeId.equals(requesterEmployeeId)) {
            throw new AccessDeniedException("You cannot approve or reject your own leave request");
        }
    }

    private String trimToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
