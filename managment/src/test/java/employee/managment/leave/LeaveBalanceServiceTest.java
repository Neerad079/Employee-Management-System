package employee.managment.leave;

import employee.managment.audit.AuditService;
import employee.managment.auth.CurrentUserService;
import employee.managment.common.exception.InvalidStateException;
import employee.managment.employee.Employee;
import employee.managment.employee.EmployeeRepository;
import employee.managment.employee.EmployeeStatus;
import employee.managment.leave.dto.AllocateBalanceRequest;
import employee.managment.leave.dto.BulkGrantBalanceRequest;
import employee.managment.leave.dto.LeaveBalanceResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LeaveBalanceServiceTest {

    @Mock private LeaveBalanceRepository leaveBalanceRepository;
    @Mock private EmployeeRepository employeeRepository;
    @Mock private LeaveTypeRepository leaveTypeRepository;
    @Mock private CurrentUserService currentUserService;
    @Mock private AuditService auditService;

    private LeaveBalanceService service;

    @BeforeEach
    void setUp() {
        service = new LeaveBalanceService(
                leaveBalanceRepository, employeeRepository, leaveTypeRepository, currentUserService, auditService
        );
    }

    @Test
    void allocateRejectsAllocationLowerThanUsedDaysAndExitedEmployee() {
        Employee active = Employee.builder().employeeId(1L).employeeCode(101).firstName("Riya").status(EmployeeStatus.ACTIVE).build();
        Employee exited = Employee.builder().employeeId(2L).employeeCode(102).firstName("Former").status(EmployeeStatus.EXITED).build();
        LeaveType annual = LeaveType.builder().id(5L).name("Annual").yearlyQuota(12).build();
        LeaveBalance existing = LeaveBalance.builder()
                .id(10L).employee(active).leaveType(annual).year(2027).allocated(10).used(6).build();

        when(employeeRepository.findById(2L)).thenReturn(Optional.of(exited));
        assertThatThrownBy(() -> service.allocateOrAdjustBalance(new AllocateBalanceRequest(2L, 5L, 2027, 10)))
                .isInstanceOf(InvalidStateException.class)
                .hasMessageContaining("exited employee");

        when(employeeRepository.findById(1L)).thenReturn(Optional.of(active));
        when(leaveTypeRepository.findById(5L)).thenReturn(Optional.of(annual));
        when(leaveBalanceRepository.findByEmployee_EmployeeIdAndLeaveType_IdAndYear(1L, 5L, 2027))
                .thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> service.allocateOrAdjustBalance(new AllocateBalanceRequest(1L, 5L, 2027, 4)))
                .isInstanceOf(InvalidStateException.class)
                .hasMessageContaining("cannot be less than already used days");
    }

    @Test
    void bulkGrantAddsDaysOnlyToActiveEmployees() {
        Employee e1 = Employee.builder().employeeId(1L).employeeCode(101).firstName("A").status(EmployeeStatus.ACTIVE).build();
        Employee e2 = Employee.builder().employeeId(2L).employeeCode(102).firstName("B").status(EmployeeStatus.ACTIVE).build();
        LeaveType annual = LeaveType.builder().id(5L).name("Annual").yearlyQuota(12).build();
        LeaveBalance e1Existing = LeaveBalance.builder()
                .id(11L).employee(e1).leaveType(annual).year(2027).allocated(4).used(1).build();

        when(leaveTypeRepository.findById(5L)).thenReturn(Optional.of(annual));
        when(employeeRepository.findByStatusOrderByEmployeeIdAsc(EmployeeStatus.ACTIVE)).thenReturn(List.of(e1, e2));
        when(leaveBalanceRepository.findByEmployee_EmployeeIdAndLeaveType_IdAndYear(1L, 5L, 2027))
                .thenReturn(Optional.of(e1Existing));
        when(leaveBalanceRepository.findByEmployee_EmployeeIdAndLeaveType_IdAndYear(2L, 5L, 2027))
                .thenReturn(Optional.empty());
        when(leaveBalanceRepository.save(any(LeaveBalance.class))).thenAnswer(inv -> inv.getArgument(0));

        List<LeaveBalanceResponse> responses = service.bulkGrantToActiveEmployees(
                new BulkGrantBalanceRequest(5L, 2027, 10)
        );

        assertThat(responses).hasSize(2);
        assertThat(responses.get(0).allocated()).isEqualTo(14);
        assertThat(responses.get(0).remaining()).isEqualTo(13);
        assertThat(responses.get(1).allocated()).isEqualTo(10);
        assertThat(responses.get(1).remaining()).isEqualTo(10);
    }
}
