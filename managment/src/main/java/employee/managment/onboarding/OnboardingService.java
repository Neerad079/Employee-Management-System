package employee.managment.onboarding;

import employee.managment.audit.AuditAction;
import employee.managment.audit.AuditService;
import employee.managment.auth.CurrentUserService;
import employee.managment.auth.CustomUserDetails;
import employee.managment.auth.UserAccount;
import employee.managment.auth.UserAccountRepository;
import employee.managment.common.TaskOwner;
import employee.managment.common.TaskStatus;
import employee.managment.common.exception.InvalidStateException;
import employee.managment.common.exception.ResourceNotFoundException;
import employee.managment.employee.Employee;
import employee.managment.employee.EmployeeRepository;
import employee.managment.employee.EmployeeStatus;
import employee.managment.notification.NotificationService;
import employee.managment.onboarding.dto.EmployeeOnboardingSummary;
import employee.managment.onboarding.dto.OnboardingTaskResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class OnboardingService {

    private final OnboardingTaskTemplateRepository templateRepository;
    private final OnboardingTaskRepository taskRepository;
    private final EmployeeRepository employeeRepository;
    private final UserAccountRepository userAccountRepository;
    private final CurrentUserService currentUserService;
    private final AuditService auditService;
    private final NotificationService notificationService;

    public OnboardingService(
            OnboardingTaskTemplateRepository templateRepository,
            OnboardingTaskRepository taskRepository,
            EmployeeRepository employeeRepository,
            UserAccountRepository userAccountRepository,
            CurrentUserService currentUserService,
            AuditService auditService,
            NotificationService notificationService) {
        this.templateRepository = templateRepository;
        this.taskRepository = taskRepository;
        this.employeeRepository = employeeRepository;
        this.userAccountRepository = userAccountRepository;
        this.currentUserService = currentUserService;
        this.auditService = auditService;
        this.notificationService = notificationService;
    }

    /**
     * Generates onboarding tasks from all configured templates when HR creates a new employee.
     */
    @Transactional
    @PreAuthorize("hasRole('HR')")
    public List<OnboardingTask> generateTasksForNewEmployee(Employee employee) {
        List<OnboardingTaskTemplate> templates = templateRepository.findAllByOrderByDueAfterDaysAscIdAsc();
        if (templates.isEmpty()) {
            return List.of();
        }

        LocalDate baseDate = employee.getJoiningDate() != null ? employee.getJoiningDate() : LocalDate.now();
        List<OnboardingTask> tasks = templates.stream()
                .map(template -> OnboardingTask.builder()
                        .employee(employee)
                        .title(template.getTitle())
                        .description(template.getDescription())
                        .owner(template.getOwner())
                        .status(TaskStatus.PENDING)
                        .dueDate(baseDate.plusDays(template.getDueAfterDays()))
                        .build())
                .toList();

        return taskRepository.saveAll(tasks);
    }

    @PreAuthorize("hasRole('HR')")
    public List<EmployeeOnboardingSummary> getOnboardingOverview(boolean onlyOnboardingStatus) {
        List<Employee> employees = onlyOnboardingStatus
                ? employeeRepository.findByStatusOrderByEmployeeIdAsc(EmployeeStatus.ONBOARDING)
                : employeeRepository.findAllByOrderByEmployeeIdAsc();

        Map<Long, List<OnboardingTask>> tasksByEmployee = taskRepository
                .findAllByOrderByEmployee_EmployeeIdAscDueDateAscIdAsc()
                .stream()
                .collect(Collectors.groupingBy(t -> t.getEmployee().getEmployeeId()));

        List<EmployeeOnboardingSummary> summaries = new ArrayList<>();
        for (Employee emp : employees) {
            List<OnboardingTask> empTasks = tasksByEmployee.getOrDefault(emp.getEmployeeId(), List.of());
            if (!onlyOnboardingStatus && emp.getStatus() != EmployeeStatus.ONBOARDING && empTasks.isEmpty()) {
                continue;
            }
            long verified = empTasks.stream().filter(t -> t.getStatus() == TaskStatus.VERIFIED).count();
            long doneOrVerified = empTasks.stream()
                    .filter(t -> t.getStatus() == TaskStatus.DONE || t.getStatus() == TaskStatus.VERIFIED)
                    .count();
            summaries.add(new EmployeeOnboardingSummary(
                    emp.getEmployeeId(),
                    emp.getEmployeeCode(),
                    emp.getFullName(),
                    emp.getDepartment(),
                    emp.getJoiningDate(),
                    emp.getStatus(),
                    empTasks.size(),
                    doneOrVerified,
                    verified
            ));
        }
        return summaries;
    }

    @PreAuthorize("hasRole('HR')")
    public List<OnboardingTaskResponse> getTasksForEmployee(Long employeeId) {
        if (!employeeRepository.existsById(employeeId)) {
            throw new ResourceNotFoundException("Employee with id " + employeeId + " not found");
        }
        return taskRepository.findByEmployee_EmployeeIdOrderByDueDateAscIdAsc(employeeId)
                .stream()
                .map(OnboardingMapper::toTaskResponse)
                .toList();
    }

    @PreAuthorize("hasRole('EMPLOYEE')")
    public List<OnboardingTaskResponse> getMyOnboardingTasks() {
        Long employeeId = currentUserService.getCurrentEmployeeId();
        return taskRepository.findByEmployee_EmployeeIdOrderByDueDateAscIdAsc(employeeId)
                .stream()
                .map(OnboardingMapper::toTaskResponse)
                .toList();
    }

    /**
     * Marks an EMPLOYEE-owned onboarding task as DONE for the authenticated employee.
     */
    @Transactional
    @PreAuthorize("hasRole('EMPLOYEE')")
    public OnboardingTaskResponse completeMyTask(Long taskId) {
        Long myEmployeeId = currentUserService.getCurrentEmployeeId();
        OnboardingTask task = taskRepository.findWithDetailsById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Onboarding task with id " + taskId + " not found"));

        if (!task.getEmployee().getEmployeeId().equals(myEmployeeId)) {
            throw new AccessDeniedException("You can only complete your own onboarding tasks");
        }
        if (task.getOwner() != TaskOwner.EMPLOYEE) {
            throw new AccessDeniedException("This onboarding task is owned by HR");
        }
        if (!task.getStatus().canTransitionTo(TaskStatus.DONE)) {
            throw new InvalidStateException(
                    "Cannot mark task as DONE from status " + task.getStatus()
            );
        }

        task.setStatus(TaskStatus.DONE);
        task.setCompletedAt(LocalDateTime.now());
        return OnboardingMapper.toTaskResponse(taskRepository.save(task));
    }

    /**
     * Marks an HR-owned onboarding task as DONE.
     */
    @Transactional
    @PreAuthorize("hasRole('HR')")
    public OnboardingTaskResponse completeHrTask(Long taskId) {
        OnboardingTask task = taskRepository.findWithDetailsById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Onboarding task with id " + taskId + " not found"));

        if (task.getOwner() != TaskOwner.HR) {
            throw new InvalidStateException("Only HR-owned tasks can be completed by HR; employee tasks must be completed by the employee");
        }
        if (!task.getStatus().canTransitionTo(TaskStatus.DONE)) {
            throw new InvalidStateException(
                    "Cannot mark task as DONE from status " + task.getStatus()
            );
        }

        task.setStatus(TaskStatus.DONE);
        task.setCompletedAt(LocalDateTime.now());
        return OnboardingMapper.toTaskResponse(taskRepository.save(task));
    }

    /**
     * Verifies a DONE onboarding task. When all onboarding tasks for an ONBOARDING
     * employee reach VERIFIED, automatically promotes the employee to ACTIVE.
     */
    @Transactional
    @PreAuthorize("hasRole('HR')")
    public OnboardingTaskResponse verifyTask(Long taskId) {
        CustomUserDetails verifier = currentUserService.getCurrentUser();
        OnboardingTask task = taskRepository.findWithDetailsById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Onboarding task with id " + taskId + " not found"));

        if (verifier.getEmployeeId() != null
                && verifier.getEmployeeId().equals(task.getEmployee().getEmployeeId())) {
            throw new AccessDeniedException("You cannot verify your own onboarding tasks");
        }

        if (!task.getStatus().canTransitionTo(TaskStatus.VERIFIED)) {
            throw new InvalidStateException(
                    "Task must be DONE before HR can verify it (current status: " + task.getStatus() + ")"
            );
        }

        UserAccount verifierAccount = userAccountRepository.findById(verifier.getUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Verifier account not found"));

        task.setStatus(TaskStatus.VERIFIED);
        task.setVerifiedBy(verifierAccount);
        OnboardingTask saved = taskRepository.save(task);

        Employee employee = saved.getEmployee();
        if (employee.getStatus() == EmployeeStatus.ONBOARDING) {
            long totalTasks = taskRepository.countByEmployee_EmployeeId(employee.getEmployeeId());
            long unverifiedTasks = taskRepository.countByEmployee_EmployeeIdAndStatusNot(
                    employee.getEmployeeId(), TaskStatus.VERIFIED);
            if (totalTasks > 0 && unverifiedTasks == 0) {
                employee.setStatus(EmployeeStatus.ACTIVE);
                employeeRepository.save(employee);
                auditService.record(
                        AuditAction.ONBOARDING_COMPLETED,
                        "EMPLOYEE",
                        employee.getEmployeeId(),
                        "All " + totalTasks + " onboarding tasks verified; promoted " + employee.getEmail() + " to ACTIVE"
                );
                notificationService.sendOnboardingCompletedEmail(employee.getEmail(), employee.getFullName());
            }
        }

        return OnboardingMapper.toTaskResponse(saved);
    }
}
