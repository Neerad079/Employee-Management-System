package employee.managment.separation;

import employee.managment.audit.AuditAction;
import employee.managment.audit.AuditService;
import employee.managment.auth.CurrentUserService;
import employee.managment.auth.CustomUserDetails;
import employee.managment.auth.UserAccount;
import employee.managment.auth.UserAccountRepository;
import employee.managment.auth.UserProvisioningService;
import employee.managment.common.TaskOwner;
import employee.managment.common.TaskStatus;
import employee.managment.common.exception.InvalidStateException;
import employee.managment.common.exception.ResourceNotFoundException;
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
import java.util.Optional;
import java.util.Set;

@Service
@Transactional(readOnly = true)
public class SeparationService {

    private static final Set<SeparationStatus> OPEN_STATUSES = EnumSet.of(
            SeparationStatus.SUBMITTED,
            SeparationStatus.ACCEPTED,
            SeparationStatus.IN_CLEARANCE
    );

    private final SeparationRequestRepository separationRepository;
    private final ExitTaskTemplateRepository exitTemplateRepository;
    private final ExitTaskRepository exitTaskRepository;
    private final EmployeeRepository employeeRepository;
    private final UserAccountRepository userAccountRepository;
    private final CurrentUserService currentUserService;
    private final UserProvisioningService userProvisioningService;
    private final LeaveRequestService leaveRequestService;
    private final AuditService auditService;
    private final NotificationService notificationService;
    private final Clock clock;

    @Autowired
    public SeparationService(
            SeparationRequestRepository separationRepository,
            ExitTaskTemplateRepository exitTemplateRepository,
            ExitTaskRepository exitTaskRepository,
            EmployeeRepository employeeRepository,
            UserAccountRepository userAccountRepository,
            CurrentUserService currentUserService,
            UserProvisioningService userProvisioningService,
            LeaveRequestService leaveRequestService,
            AuditService auditService,
            NotificationService notificationService) {
        this(separationRepository, exitTemplateRepository, exitTaskRepository,
                employeeRepository, userAccountRepository, currentUserService,
                userProvisioningService, leaveRequestService, auditService,
                notificationService, Clock.systemDefaultZone());
    }

    SeparationService(
            SeparationRequestRepository separationRepository,
            ExitTaskTemplateRepository exitTemplateRepository,
            ExitTaskRepository exitTaskRepository,
            EmployeeRepository employeeRepository,
            UserAccountRepository userAccountRepository,
            CurrentUserService currentUserService,
            UserProvisioningService userProvisioningService,
            LeaveRequestService leaveRequestService,
            AuditService auditService,
            NotificationService notificationService,
            Clock clock) {
        this.separationRepository = separationRepository;
        this.exitTemplateRepository = exitTemplateRepository;
        this.exitTaskRepository = exitTaskRepository;
        this.employeeRepository = employeeRepository;
        this.userAccountRepository = userAccountRepository;
        this.currentUserService = currentUserService;
        this.userProvisioningService = userProvisioningService;
        this.leaveRequestService = leaveRequestService;
        this.auditService = auditService;
        this.notificationService = notificationService;
        this.clock = clock;
    }

    // ==================== Employee Self-Service ====================

    @Transactional
    @PreAuthorize("hasRole('EMPLOYEE')")
    public SeparationRequestResponse submitSeparation(SubmitSeparationRequest request) {
        Long employeeId = currentUserService.getCurrentEmployeeId();
        Employee employee = employeeRepository.findById(employeeId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee profile not found"));

        if (employee.getStatus() != EmployeeStatus.ACTIVE) {
            throw new InvalidStateException(
                    "Only ACTIVE employees can submit a separation request (current status: " + employee.getStatus() + ")"
            );
        }

        if (separationRepository.existsByEmployee_EmployeeIdAndStatusIn(employeeId, OPEN_STATUSES)) {
            throw new InvalidStateException("You already have an open separation request");
        }

        LocalDate today = LocalDate.now(clock);
        if (request.requestedLastDay().isBefore(today)) {
            throw new IllegalArgumentException("Requested last working day must be today or later");
        }

        SeparationRequest saved = separationRepository.save(SeparationRequest.builder()
                .employee(employee)
                .reason(request.reason().trim())
                .requestedLastDay(request.requestedLastDay())
                .status(SeparationStatus.SUBMITTED)
                .build());

        auditService.record(
                AuditAction.SEPARATION_SUBMITTED,
                "SEPARATION_REQUEST",
                saved.getId(),
                "Separation submitted by " + employee.getEmail()
                        + " (requested last day: " + saved.getRequestedLastDay() + ")"
        );

        return SeparationMapper.toSeparationResponse(saved);
    }

    @PreAuthorize("hasRole('EMPLOYEE')")
    public List<SeparationRequestResponse> getMySeparations() {
        Long employeeId = currentUserService.getCurrentEmployeeId();
        return separationRepository.findByEmployee_EmployeeIdOrderByCreatedAtDesc(employeeId)
                .stream()
                .map(SeparationMapper::toSeparationResponse)
                .toList();
    }

    @PreAuthorize("hasRole('EMPLOYEE')")
    public Optional<SeparationDetailResponse> getMyOpenSeparationDetail() {
        Long employeeId = currentUserService.getCurrentEmployeeId();
        return separationRepository.findByEmployee_EmployeeIdOrderByCreatedAtDesc(employeeId)
                .stream()
                .filter(req -> req.getStatus().isOpen())
                .findFirst()
                .map(this::buildDetailResponse);
    }

    @Transactional
    @PreAuthorize("hasRole('EMPLOYEE')")
    public SeparationRequestResponse withdrawMySeparation(Long separationId) {
        Long myEmployeeId = currentUserService.getCurrentEmployeeId();
        SeparationRequest separation = findSeparationOrThrow(separationId);

        if (!separation.getEmployee().getEmployeeId().equals(myEmployeeId)) {
            throw new AccessDeniedException("You can only withdraw your own separation request");
        }

        if (!separation.getStatus().canTransitionTo(SeparationStatus.WITHDRAWN)) {
            throw new InvalidStateException(
                    "Cannot withdraw separation request in status " + separation.getStatus()
            );
        }

        separation.setStatus(SeparationStatus.WITHDRAWN);
        SeparationRequest saved = separationRepository.save(separation);

        Employee employee = saved.getEmployee();
        if (employee.getStatus() == EmployeeStatus.NOTICE_PERIOD) {
            if (!employee.getStatus().canTransitionTo(EmployeeStatus.ACTIVE)) {
                throw new InvalidStateException("Cannot revert employee status to ACTIVE");
            }
            employee.setStatus(EmployeeStatus.ACTIVE);
            employeeRepository.save(employee);
        }

        auditService.record(
                AuditAction.SEPARATION_WITHDRAWN,
                "SEPARATION_REQUEST",
                saved.getId(),
                "Separation withdrawn by " + employee.getEmail() + " (status restored to ACTIVE if in notice period)"
        );

        return SeparationMapper.toSeparationResponse(saved);
    }

    @Transactional
    @PreAuthorize("hasRole('EMPLOYEE')")
    public ExitTaskResponse completeMyExitTask(Long taskId) {
        Long myEmployeeId = currentUserService.getCurrentEmployeeId();
        ExitTask task = exitTaskRepository.findWithDetailsById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Exit task with id " + taskId + " not found"));

        if (!task.getEmployee().getEmployeeId().equals(myEmployeeId)) {
            throw new AccessDeniedException("You can only complete your own exit tasks");
        }
        if (task.getOwner() != TaskOwner.EMPLOYEE) {
            throw new AccessDeniedException("This exit task is owned by HR");
        }

        return markExitTaskDone(task);
    }

    // ==================== HR Operations ====================

    @PreAuthorize("hasRole('HR')")
    public List<SeparationRequestResponse> getSeparations(String filter) {
        List<SeparationRequest> list;
        if (filter == null || filter.isBlank() || "OPEN".equalsIgnoreCase(filter)) {
            list = separationRepository.findByStatusInOrderByCreatedAtAsc(OPEN_STATUSES);
        } else if ("ALL".equalsIgnoreCase(filter)) {
            list = separationRepository.findAllByOrderByCreatedAtDesc();
        } else {
            SeparationStatus status = parseStatus(filter);
            list = separationRepository.findByStatusOrderByCreatedAtAsc(status);
        }
        return list.stream()
                .map(SeparationMapper::toSeparationResponse)
                .toList();
    }

    @PreAuthorize("hasRole('HR')")
    public SeparationDetailResponse getSeparationDetail(Long separationId) {
        return buildDetailResponse(findSeparationOrThrow(separationId));
    }

    @PreAuthorize("hasRole('HR')")
    public long countOpenSeparations() {
        return separationRepository.countByStatusIn(OPEN_STATUSES);
    }

    @Transactional
    @PreAuthorize("hasRole('HR')")
    public SeparationDetailResponse acceptSeparation(Long separationId, AcceptSeparationRequest request) {
        CustomUserDetails actor = currentUserService.getCurrentUser();
        SeparationRequest separation = findSeparationOrThrow(separationId);
        ensureNotSelfAction(actor, separation.getEmployee().getEmployeeId());

        if (!separation.getStatus().canTransitionTo(SeparationStatus.ACCEPTED)) {
            throw new InvalidStateException(
                    "Cannot accept separation request in status " + separation.getStatus()
            );
        }

        LocalDate today = LocalDate.now(clock);
        if (request.approvedLastDay().isBefore(today)) {
            throw new IllegalArgumentException("Approved last working day must be today or later");
        }

        Employee employee = separation.getEmployee();
        if (!employee.getStatus().canTransitionTo(EmployeeStatus.NOTICE_PERIOD)) {
            throw new InvalidStateException(
                    "Cannot move employee from " + employee.getStatus() + " to NOTICE_PERIOD"
            );
        }

        separation.setStatus(SeparationStatus.ACCEPTED);
        separation.setApprovedLastDay(request.approvedLastDay());
        separation.setHrComment(trimToNull(request.hrComment()));
        separation.setDecidedAt(LocalDateTime.now(clock));
        SeparationRequest saved = separationRepository.save(separation);

        employee.setStatus(EmployeeStatus.NOTICE_PERIOD);
        employeeRepository.save(employee);

        List<ExitTaskTemplate> templates = exitTemplateRepository.findAllByOrderByDueAfterDaysAscIdAsc();
        if (!templates.isEmpty()) {
            List<ExitTask> exitTasks = templates.stream()
                    .map(template -> ExitTask.builder()
                            .employee(employee)
                            .separationRequest(saved)
                            .title(template.getTitle())
                            .description(template.getDescription())
                            .owner(template.getOwner())
                            .status(TaskStatus.PENDING)
                            .dueDate(today.plusDays(template.getDueAfterDays()))
                            .build())
                    .toList();
            exitTaskRepository.saveAll(exitTasks);
        }

        auditService.record(
                AuditAction.SEPARATION_ACCEPTED,
                "SEPARATION_REQUEST",
                saved.getId(),
                "Separation accepted for " + employee.getEmail()
                        + " (approved last day: " + saved.getApprovedLastDay() + ")"
        );
        notificationService.sendSeparationStatusEmail(
                employee.getEmail(),
                employee.getFullName(),
                SeparationStatus.ACCEPTED,
                saved.getApprovedLastDay(),
                saved.getHrComment()
        );

        return buildDetailResponse(saved);
    }

    @Transactional
    @PreAuthorize("hasRole('HR')")
    public SeparationRequestResponse rejectSeparation(Long separationId, String hrComment) {
        CustomUserDetails actor = currentUserService.getCurrentUser();
        SeparationRequest separation = findSeparationOrThrow(separationId);
        ensureNotSelfAction(actor, separation.getEmployee().getEmployeeId());

        if (!separation.getStatus().canTransitionTo(SeparationStatus.REJECTED)) {
            throw new InvalidStateException(
                    "Cannot reject separation request in status " + separation.getStatus()
            );
        }

        if (hrComment == null || hrComment.isBlank()) {
            throw new IllegalArgumentException("A comment is mandatory when rejecting a separation request");
        }

        separation.setStatus(SeparationStatus.REJECTED);
        separation.setHrComment(hrComment.trim());
        separation.setDecidedAt(LocalDateTime.now(clock));

        SeparationRequest saved = separationRepository.save(separation);
        Employee employee = saved.getEmployee();
        auditService.record(
                AuditAction.SEPARATION_REJECTED,
                "SEPARATION_REQUEST",
                saved.getId(),
                "Separation rejected for " + employee.getEmail() + ": " + saved.getHrComment()
        );
        notificationService.sendSeparationStatusEmail(
                employee.getEmail(),
                employee.getFullName(),
                SeparationStatus.REJECTED,
                null,
                saved.getHrComment()
        );

        return SeparationMapper.toSeparationResponse(saved);
    }

    @Transactional
    @PreAuthorize("hasRole('HR')")
    public SeparationRequestResponse startClearance(Long separationId) {
        CustomUserDetails actor = currentUserService.getCurrentUser();
        SeparationRequest separation = findSeparationOrThrow(separationId);
        ensureNotSelfAction(actor, separation.getEmployee().getEmployeeId());

        if (!separation.getStatus().canTransitionTo(SeparationStatus.IN_CLEARANCE)) {
            throw new InvalidStateException(
                    "Cannot start clearance from status " + separation.getStatus()
            );
        }

        separation.setStatus(SeparationStatus.IN_CLEARANCE);
        return SeparationMapper.toSeparationResponse(separationRepository.save(separation));
    }

    @Transactional
    @PreAuthorize("hasRole('HR')")
    public ExitTaskResponse completeHrExitTask(Long taskId) {
        CustomUserDetails actor = currentUserService.getCurrentUser();
        ExitTask task = exitTaskRepository.findWithDetailsById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Exit task with id " + taskId + " not found"));

        ensureNotSelfAction(actor, task.getEmployee().getEmployeeId());

        if (task.getOwner() != TaskOwner.HR) {
            throw new InvalidStateException("Only HR-owned exit tasks can be completed by HR");
        }

        return markExitTaskDone(task);
    }

    @Transactional
    @PreAuthorize("hasRole('HR')")
    public ExitTaskResponse verifyExitTask(Long taskId) {
        CustomUserDetails actor = currentUserService.getCurrentUser();
        ExitTask task = exitTaskRepository.findWithDetailsById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Exit task with id " + taskId + " not found"));

        ensureNotSelfAction(actor, task.getEmployee().getEmployeeId());
        ensureSeparationInClearanceWindow(task.getSeparationRequest());

        if (!task.getStatus().canTransitionTo(TaskStatus.VERIFIED)) {
            throw new InvalidStateException(
                    "Exit task must be DONE before HR can verify it (current status: " + task.getStatus() + ")"
            );
        }

        UserAccount verifier = userAccountRepository.findById(actor.getUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Verifier account not found"));

        task.setStatus(TaskStatus.VERIFIED);
        task.setVerifiedBy(verifier);
        return SeparationMapper.toExitTaskResponse(exitTaskRepository.save(task));
    }

    /**
     * Finalizes offboarding atomically once all exit tasks are DONE/VERIFIED:
     * 1. Marks separation request COMPLETED
     * 2. Transitions employee to EXITED and sets exit_date
     * 3. Disables login account and expires all active HTTP sessions via SessionRegistry
     * 4. Cancels any PENDING leave requests for the employee
     */
    @Transactional
    @PreAuthorize("hasRole('HR')")
    public SeparationDetailResponse completeSeparation(Long separationId) {
        CustomUserDetails actor = currentUserService.getCurrentUser();
        SeparationRequest separation = findSeparationOrThrow(separationId);
        Employee employee = separation.getEmployee();
        ensureNotSelfAction(actor, employee.getEmployeeId());

        if (!separation.getStatus().canTransitionTo(SeparationStatus.COMPLETED)) {
            throw new InvalidStateException(
                    "Separation must be IN_CLEARANCE before completion (current status: " + separation.getStatus() + ")"
            );
        }

        long pendingTasks = exitTaskRepository.countBySeparationRequest_IdAndStatus(separationId, TaskStatus.PENDING);
        if (pendingTasks > 0) {
            throw new InvalidStateException(
                    "All exit tasks must be marked DONE before completing offboarding (" + pendingTasks + " still pending)"
            );
        }

        if (!employee.getStatus().canTransitionTo(EmployeeStatus.EXITED)) {
            throw new InvalidStateException(
                    "Cannot transition employee from " + employee.getStatus() + " to EXITED"
            );
        }

        separation.setStatus(SeparationStatus.COMPLETED);
        SeparationRequest savedSeparation = separationRepository.save(separation);

        LocalDate effectiveExitDate = separation.getApprovedLastDay() != null
                ? separation.getApprovedLastDay()
                : LocalDate.now(clock);
        employee.setStatus(EmployeeStatus.EXITED);
        employee.setExitDate(effectiveExitDate);
        employeeRepository.save(employee);

        userProvisioningService.disableAccountForEmployee(employee.getEmployeeId());
        int cancelledLeaves = leaveRequestService.cancelAllPendingRequestsForEmployee(employee.getEmployeeId());

        auditService.record(
                AuditAction.SEPARATION_COMPLETED,
                "SEPARATION_REQUEST",
                savedSeparation.getId(),
                "Completed offboarding for " + employee.getEmail()
                        + " (exitDate=" + effectiveExitDate
                        + ", accountDisabled=true, cancelledPendingLeaves=" + cancelledLeaves + ")"
        );
        notificationService.sendSeparationStatusEmail(
                employee.getEmail(),
                employee.getFullName(),
                SeparationStatus.COMPLETED,
                effectiveExitDate,
                savedSeparation.getHrComment()
        );

        return buildDetailResponse(savedSeparation);
    }

    private ExitTaskResponse markExitTaskDone(ExitTask task) {
        SeparationRequest separation = task.getSeparationRequest();
        ensureSeparationInClearanceWindow(separation);

        if (!task.getStatus().canTransitionTo(TaskStatus.DONE)) {
            throw new InvalidStateException(
                    "Cannot mark exit task as DONE from status " + task.getStatus()
            );
        }

        task.setStatus(TaskStatus.DONE);
        task.setCompletedAt(LocalDateTime.now(clock));
        ExitTask savedTask = exitTaskRepository.save(task);

        if (separation.getStatus() == SeparationStatus.ACCEPTED) {
            separation.setStatus(SeparationStatus.IN_CLEARANCE);
            separationRepository.save(separation);
        }

        return SeparationMapper.toExitTaskResponse(savedTask);
    }

    private void ensureSeparationInClearanceWindow(SeparationRequest separation) {
        if (separation.getStatus() != SeparationStatus.ACCEPTED
                && separation.getStatus() != SeparationStatus.IN_CLEARANCE) {
            throw new InvalidStateException(
                    "Exit tasks can only be updated while separation is ACCEPTED or IN_CLEARANCE (current status: "
                            + separation.getStatus() + ")"
            );
        }
    }

    private void ensureNotSelfAction(CustomUserDetails actor, Long targetEmployeeId) {
        if (actor.getEmployeeId() != null && actor.getEmployeeId().equals(targetEmployeeId)) {
            throw new AccessDeniedException("You cannot act on your own separation request in an HR capacity");
        }
    }

    private SeparationRequest findSeparationOrThrow(Long separationId) {
        return separationRepository.findWithEmployeeById(separationId)
                .orElseThrow(() -> new ResourceNotFoundException("Separation request with id " + separationId + " not found"));
    }

    private SeparationDetailResponse buildDetailResponse(SeparationRequest separation) {
        List<ExitTaskResponse> tasks = exitTaskRepository
                .findBySeparationRequest_IdOrderByDueDateAscIdAsc(separation.getId())
                .stream()
                .map(SeparationMapper::toExitTaskResponse)
                .toList();
        return new SeparationDetailResponse(
                SeparationMapper.toSeparationResponse(separation),
                tasks
        );
    }

    private SeparationStatus parseStatus(String raw) {
        try {
            return SeparationStatus.valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Invalid separation status filter: " + raw);
        }
    }

    private String trimToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
