package employee.managment.employee;

import employee.managment.audit.AuditAction;
import employee.managment.audit.AuditService;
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
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Service
@Transactional(readOnly = true)
@PreAuthorize("hasRole('HR')")
public class EmployeeService {

    private final EmployeeRepository employeeRepository;
    private final UserProvisioningService userProvisioningService;
    private final OnboardingService onboardingService;
    private final AuditService auditService;
    private final NotificationService notificationService;

    public EmployeeService(
            EmployeeRepository employeeRepository,
            UserProvisioningService userProvisioningService,
            OnboardingService onboardingService,
            AuditService auditService,
            NotificationService notificationService) {
        this.employeeRepository = employeeRepository;
        this.userProvisioningService = userProvisioningService;
        this.onboardingService = onboardingService;
        this.auditService = auditService;
        this.notificationService = notificationService;
    }

    public List<EmployeeResponse> getAllEmployees() {
        return employeeRepository.findAllByOrderByEmployeeIdAsc()
                .stream()
                .map(EmployeeMapper::toResponse)
                .toList();
    }

    public EmployeeResponse getEmployeeById(Long id) {
        Employee employee = findEmployeeOrThrow(id);
        return EmployeeMapper.toResponse(employee);
    }

    public Optional<UserProvisioningService.AccountSummary> getEmployeeAccountSummary(Long employeeId) {
        return userProvisioningService.findAccountSummaryByEmployeeId(employeeId);
    }

    public List<EmployeeResponse> searchEmployees(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return getAllEmployees();
        }
        return employeeRepository.searchEmployees(keyword.trim())
                .stream()
                .map(EmployeeMapper::toResponse)
                .toList();
    }

    public List<EmployeeResponse> getAvailableManagers(Long excludeEmployeeId) {
        return employeeRepository.findByStatusNotOrderByFirstNameAsc(EmployeeStatus.EXITED)
                .stream()
                .filter(emp -> excludeEmployeeId == null || !emp.getEmployeeId().equals(excludeEmployeeId))
                .map(EmployeeMapper::toResponse)
                .toList();
    }

    @Transactional
    public CreatedEmployeeResponse createEmployee(CreateEmployeeRequest request) {
        String normalizedEmail = normalizeEmail(request.email());

        if (employeeRepository.existsByEmployeeCode(request.employeeCode())) {
            throw new DuplicateFieldException("employeeCode", "Employee code already exists");
        }
        if (employeeRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new DuplicateFieldException("email", "Email already exists");
        }

        Employee manager = resolveManager(request.managerId(), null);

        Employee employee = Employee.builder()
                .employeeCode(request.employeeCode())
                .firstName(request.firstName().trim())
                .lastName(trimToNull(request.lastName()))
                .email(normalizedEmail)
                .phoneNo(request.phoneNo().trim())
                .department(request.department().trim())
                .designation(request.designation().trim())
                .salary(request.salary())
                .joiningDate(request.joiningDate())
                .status(EmployeeStatus.ONBOARDING)
                .manager(manager)
                .build();

        Employee saved = employeeRepository.save(employee);
        UserProvisioningService.ProvisionedAccount account =
                userProvisioningService.createAccountForEmployee(saved, request.role());
        onboardingService.generateTasksForNewEmployee(saved);

        auditService.record(
                AuditAction.EMPLOYEE_CREATED,
                "EMPLOYEE",
                saved.getEmployeeId(),
                "Created employee " + saved.getFullName() + " (" + saved.getEmail() + ", role=" + account.role() + ")"
        );
        notificationService.sendWelcomeEmail(saved.getEmail(), saved.getFullName());

        return new CreatedEmployeeResponse(
                EmployeeMapper.toResponse(saved),
                account.email(),
                account.role(),
                account.temporaryPassword(),
                account.mustChangePassword()
        );
    }

    @Transactional
    public EmployeeResponse updateEmployee(Long id, UpdateEmployeeRequest request) {
        Employee employee = findEmployeeOrThrow(id);

        if (employee.getStatus() == EmployeeStatus.EXITED) {
            throw new InvalidStateException("Exited employee records are read-only and cannot be modified");
        }

        String normalizedEmail = normalizeEmail(request.email());

        if (employeeRepository.existsByEmployeeCodeAndEmployeeIdNot(request.employeeCode(), id)) {
            throw new DuplicateFieldException("employeeCode", "Employee code already exists");
        }
        if (employeeRepository.existsByEmailIgnoreCaseAndEmployeeIdNot(normalizedEmail, id)) {
            throw new DuplicateFieldException("email", "Email already exists");
        }

        Employee manager = resolveManager(request.managerId(), id);

        employee.setEmployeeCode(request.employeeCode());
        employee.setFirstName(request.firstName().trim());
        employee.setLastName(trimToNull(request.lastName()));
        employee.setEmail(normalizedEmail);
        employee.setPhoneNo(request.phoneNo().trim());
        employee.setDepartment(request.department().trim());
        employee.setDesignation(request.designation().trim());
        employee.setSalary(request.salary());
        employee.setJoiningDate(request.joiningDate());
        employee.setManager(manager);

        userProvisioningService.syncEmailForEmployee(id, normalizedEmail);

        Employee saved = employeeRepository.save(employee);
        return EmployeeMapper.toResponse(saved);
    }

    @Transactional
    public EmployeeResponse transitionStatus(Long id, EmployeeStatus targetStatus) {
        Employee employee = findEmployeeOrThrow(id);
        EmployeeStatus currentStatus = employee.getStatus();

        if (!currentStatus.canTransitionTo(targetStatus)) {
            throw new InvalidStateException(
                    "Cannot transition employee status from " + currentStatus + " to " + targetStatus
            );
        }

        employee.setStatus(targetStatus);
        if (targetStatus == EmployeeStatus.EXITED) {
            employee.setExitDate(LocalDate.now());
            userProvisioningService.disableAccountForEmployee(id);
        }

        Employee saved = employeeRepository.save(employee);
        auditService.record(
                AuditAction.EMPLOYEE_STATUS_CHANGED,
                "EMPLOYEE",
                saved.getEmployeeId(),
                "Status changed from " + currentStatus + " to " + targetStatus + " for " + saved.getEmail()
        );
        return EmployeeMapper.toResponse(saved);
    }

    /**
     * Soft-deletes an employee by marking them EXITED, recording exitDate,
     * disabling their login account, and immediately expiring active sessions.
     */
    @Transactional
    public EmployeeResponse deactivateEmployee(Long id) {
        Employee employee = findEmployeeOrThrow(id);

        if (employee.getStatus() == EmployeeStatus.EXITED) {
            throw new InvalidStateException("Employee with id " + id + " is already exited");
        }

        EmployeeStatus previousStatus = employee.getStatus();
        employee.setStatus(EmployeeStatus.EXITED);
        employee.setExitDate(LocalDate.now());
        userProvisioningService.disableAccountForEmployee(id);

        Employee saved = employeeRepository.save(employee);
        auditService.record(
                AuditAction.EMPLOYEE_DEACTIVATED,
                "EMPLOYEE",
                saved.getEmployeeId(),
                "Deactivated employee " + saved.getEmail() + " (" + previousStatus + " -> EXITED)"
        );
        return EmployeeMapper.toResponse(saved);
    }

    private Employee findEmployeeOrThrow(Long id) {
        return employeeRepository.findWithManagerByEmployeeId(id)
                .orElseThrow(() -> new ResourceNotFoundException("Employee with id " + id + " not found"));
    }

    private Employee resolveManager(Long managerId, Long selfId) {
        if (managerId == null) {
            return null;
        }
        if (selfId != null && managerId.equals(selfId)) {
            throw new IllegalArgumentException("An employee cannot be their own manager");
        }
        Employee manager = employeeRepository.findById(managerId)
                .orElseThrow(() -> new ResourceNotFoundException("Manager with id " + managerId + " not found"));
        if (manager.getStatus() == EmployeeStatus.EXITED) {
            throw new InvalidStateException("Cannot assign an exited employee as manager");
        }
        return manager;
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private String trimToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
