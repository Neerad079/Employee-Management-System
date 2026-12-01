package employee.managment.leave;

import employee.managment.audit.AuditAction;
import employee.managment.audit.AuditService;
import employee.managment.auth.CurrentUserService;
import employee.managment.common.exception.InvalidStateException;
import employee.managment.common.exception.ResourceNotFoundException;
import employee.managment.employee.Employee;
import employee.managment.employee.EmployeeRepository;
import employee.managment.employee.EmployeeStatus;
import employee.managment.leave.dto.AllocateBalanceRequest;
import employee.managment.leave.dto.BulkGrantBalanceRequest;
import employee.managment.leave.dto.LeaveBalanceResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class LeaveBalanceService {

    private final LeaveBalanceRepository leaveBalanceRepository;
    private final EmployeeRepository employeeRepository;
    private final LeaveTypeRepository leaveTypeRepository;
    private final CurrentUserService currentUserService;
    private final AuditService auditService;

    public LeaveBalanceService(
            LeaveBalanceRepository leaveBalanceRepository,
            EmployeeRepository employeeRepository,
            LeaveTypeRepository leaveTypeRepository,
            CurrentUserService currentUserService,
            AuditService auditService) {
        this.leaveBalanceRepository = leaveBalanceRepository;
        this.employeeRepository = employeeRepository;
        this.leaveTypeRepository = leaveTypeRepository;
        this.currentUserService = currentUserService;
        this.auditService = auditService;
    }

    @PreAuthorize("hasRole('HR')")
    public List<LeaveBalanceResponse> getBalancesForYear(Integer year) {
        int effectiveYear = year != null ? year : LocalDate.now().getYear();
        return leaveBalanceRepository.findByYearOrderByEmployee_FirstNameAscLeaveType_NameAsc(effectiveYear)
                .stream()
                .map(LeaveMapper::toLeaveBalanceResponse)
                .toList();
    }

    @PreAuthorize("hasRole('EMPLOYEE')")
    public List<LeaveBalanceResponse> getMyBalances(Integer year) {
        Long employeeId = currentUserService.getCurrentEmployeeId();
        int effectiveYear = year != null ? year : LocalDate.now().getYear();
        return leaveBalanceRepository.findByEmployee_EmployeeIdAndYearOrderByLeaveType_NameAsc(employeeId, effectiveYear)
                .stream()
                .map(LeaveMapper::toLeaveBalanceResponse)
                .toList();
    }

    /**
     * Allocates or adjusts a single employee's leave quota for a given leave type and year.
     */
    @Transactional
    @PreAuthorize("hasRole('HR')")
    public LeaveBalanceResponse allocateOrAdjustBalance(AllocateBalanceRequest request) {
        Employee employee = employeeRepository.findById(request.employeeId())
                .orElseThrow(() -> new ResourceNotFoundException("Employee with id " + request.employeeId() + " not found"));
        if (employee.getStatus() == EmployeeStatus.EXITED) {
            throw new InvalidStateException("Cannot allocate leave balance for an exited employee");
        }

        LeaveType leaveType = leaveTypeRepository.findById(request.leaveTypeId())
                .orElseThrow(() -> new ResourceNotFoundException("Leave type with id " + request.leaveTypeId() + " not found"));

        LeaveBalance balance = leaveBalanceRepository
                .findByEmployee_EmployeeIdAndLeaveType_IdAndYear(
                        request.employeeId(), request.leaveTypeId(), request.year())
                .orElseGet(() -> LeaveBalance.builder()
                        .employee(employee)
                        .leaveType(leaveType)
                        .year(request.year())
                        .allocated(0)
                        .used(0)
                        .build());

        if (request.allocated() < balance.getUsed()) {
            throw new InvalidStateException(
                    "Allocated days (" + request.allocated() + ") cannot be less than already used days (" + balance.getUsed() + ")"
            );
        }

        balance.setAllocated(request.allocated());
        LeaveBalance saved = leaveBalanceRepository.save(balance);
        auditService.record(
                AuditAction.LEAVE_BALANCE_UPDATED,
                "LEAVE_BALANCE",
                saved.getId(),
                "Set " + leaveType.getName() + " allocation for " + employee.getEmail()
                        + " (" + request.year() + ") to " + request.allocated() + " days"
        );
        return LeaveMapper.toLeaveBalanceResponse(saved);
    }

    /**
     * Bulk grants X days of a leave type to every ACTIVE employee for the given year.
     * Existing balances have X added to their allocation; missing rows are created with allocated = X.
     */
    @Transactional
    @PreAuthorize("hasRole('HR')")
    public List<LeaveBalanceResponse> bulkGrantToActiveEmployees(BulkGrantBalanceRequest request) {
        LeaveType leaveType = leaveTypeRepository.findById(request.leaveTypeId())
                .orElseThrow(() -> new ResourceNotFoundException("Leave type with id " + request.leaveTypeId() + " not found"));

        List<Employee> activeEmployees = employeeRepository.findByStatusOrderByEmployeeIdAsc(EmployeeStatus.ACTIVE);
        List<LeaveBalanceResponse> results = new ArrayList<>(activeEmployees.size());

        for (Employee employee : activeEmployees) {
            LeaveBalance balance = leaveBalanceRepository
                    .findByEmployee_EmployeeIdAndLeaveType_IdAndYear(
                            employee.getEmployeeId(), leaveType.getId(), request.year())
                    .orElseGet(() -> LeaveBalance.builder()
                            .employee(employee)
                            .leaveType(leaveType)
                            .year(request.year())
                            .allocated(0)
                            .used(0)
                            .build());

            balance.setAllocated(balance.getAllocated() + request.days());
            LeaveBalance saved = leaveBalanceRepository.save(balance);
            results.add(LeaveMapper.toLeaveBalanceResponse(saved));
        }

        auditService.record(
                AuditAction.LEAVE_BALANCE_BULK_GRANTED,
                "LEAVE_BALANCE",
                leaveType.getId(),
                "Granted +" + request.days() + " " + leaveType.getName()
                        + " days for year " + request.year() + " to " + results.size() + " ACTIVE employee(s)"
        );

        return results;
    }
}
