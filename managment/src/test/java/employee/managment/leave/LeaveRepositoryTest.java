package employee.managment.leave;

import employee.managment.employee.Employee;
import employee.managment.employee.EmployeeRepository;
import employee.managment.employee.EmployeeStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class LeaveRepositoryTest {

    @Autowired private EmployeeRepository employeeRepository;
    @Autowired private LeaveTypeRepository leaveTypeRepository;
    @Autowired private LeaveBalanceRepository leaveBalanceRepository;
    @Autowired private LeaveRequestRepository leaveRequestRepository;

    private Employee emp1;
    private Employee emp2;
    private LeaveType annual;
    private LeaveType sick;

    @BeforeEach
    void setUp() {
        leaveRequestRepository.deleteAll();
        leaveBalanceRepository.deleteAll();
        leaveTypeRepository.deleteAll();

        emp1 = employeeRepository.saveAndFlush(Employee.builder()
                .employeeCode(801).firstName("Neha").lastName("Rao").email("neha.leave@company.com")
                .phoneNo("9876543210").department("Engineering").designation("Engineer")
                .salary(new BigDecimal("85000.00")).joiningDate(LocalDate.of(2024, 1, 1))
                .status(EmployeeStatus.ACTIVE).build());

        emp2 = employeeRepository.saveAndFlush(Employee.builder()
                .employeeCode(802).firstName("Vikram").lastName("Joshi").email("vikram.leave@company.com")
                .phoneNo("9876543211").department("Engineering").designation("Engineer")
                .salary(new BigDecimal("85000.00")).joiningDate(LocalDate.of(2024, 1, 1))
                .status(EmployeeStatus.ACTIVE).build());

        annual = leaveTypeRepository.saveAndFlush(LeaveType.builder()
                .name("Annual Leave").yearlyQuota(12).carryForward(true).build());
        sick = leaveTypeRepository.saveAndFlush(LeaveType.builder()
                .name("Sick Leave").yearlyQuota(8).carryForward(false).build());
    }

    @Test
    void overlapQueryDetectsPendingAndApprovedOverlapsAndIgnoresRejectedCancelledOrOtherEmployees() {
        Set<LeaveStatus> blocking = EnumSet.of(LeaveStatus.PENDING, LeaveStatus.APPROVED);

        // Existing APPROVED leave for emp1: Mar 10 - Mar 14
        leaveRequestRepository.saveAndFlush(LeaveRequest.builder()
                .employee(emp1).leaveType(annual)
                .startDate(LocalDate.of(2027, 3, 10)).endDate(LocalDate.of(2027, 3, 14))
                .days(5).reason("Approved trip").status(LeaveStatus.APPROVED).build());

        // Existing REJECTED leave for emp1: Mar 20 - Mar 22 (should NOT block!)
        leaveRequestRepository.saveAndFlush(LeaveRequest.builder()
                .employee(emp1).leaveType(annual)
                .startDate(LocalDate.of(2027, 3, 20)).endDate(LocalDate.of(2027, 3, 22))
                .days(3).reason("Rejected").status(LeaveStatus.REJECTED).build());

        // Existing PENDING leave for emp2: Mar 25 - Mar 26 (different employee, should NOT block emp1!)
        leaveRequestRepository.saveAndFlush(LeaveRequest.builder()
                .employee(emp2).leaveType(annual)
                .startDate(LocalDate.of(2027, 3, 25)).endDate(LocalDate.of(2027, 3, 26))
                .days(2).reason("Emp2").status(LeaveStatus.PENDING).build());

        // Exact overlap -> true
        assertThat(leaveRequestRepository.existsOverlappingRequest(
                emp1.getEmployeeId(), blocking, LocalDate.of(2027, 3, 10), LocalDate.of(2027, 3, 14))).isTrue();
        // Partial overlap at start boundary (Mar 8 - Mar 10) -> true
        assertThat(leaveRequestRepository.existsOverlappingRequest(
                emp1.getEmployeeId(), blocking, LocalDate.of(2027, 3, 8), LocalDate.of(2027, 3, 10))).isTrue();
        // Partial overlap at end boundary (Mar 14 - Mar 16) -> true
        assertThat(leaveRequestRepository.existsOverlappingRequest(
                emp1.getEmployeeId(), blocking, LocalDate.of(2027, 3, 14), LocalDate.of(2027, 3, 16))).isTrue();
        // Adjacent non-overlapping (Mar 15 - Mar 17) -> false
        assertThat(leaveRequestRepository.existsOverlappingRequest(
                emp1.getEmployeeId(), blocking, LocalDate.of(2027, 3, 15), LocalDate.of(2027, 3, 17))).isFalse();
        // Same dates as REJECTED request (Mar 20 - Mar 22) -> false
        assertThat(leaveRequestRepository.existsOverlappingRequest(
                emp1.getEmployeeId(), blocking, LocalDate.of(2027, 3, 20), LocalDate.of(2027, 3, 22))).isFalse();
        // Same dates as emp2's PENDING request (Mar 25 - Mar 26) -> false for emp1
        assertThat(leaveRequestRepository.existsOverlappingRequest(
                emp1.getEmployeeId(), blocking, LocalDate.of(2027, 3, 25), LocalDate.of(2027, 3, 26))).isFalse();
    }

    @Test
    void balanceQueriesFindExactEmployeeTypeYearAndOrderByTypeName() {
        leaveBalanceRepository.saveAndFlush(LeaveBalance.builder()
                .employee(emp1).leaveType(sick).year(2027).allocated(8).used(1).build());
        leaveBalanceRepository.saveAndFlush(LeaveBalance.builder()
                .employee(emp1).leaveType(annual).year(2027).allocated(12).used(4).build());

        List<LeaveBalance> emp1Balances = leaveBalanceRepository
                .findByEmployee_EmployeeIdAndYearOrderByLeaveType_NameAsc(emp1.getEmployeeId(), 2027);
        assertThat(emp1Balances).hasSize(2);
        assertThat(emp1Balances.get(0).getLeaveType().getName()).isEqualTo("Annual Leave");
        assertThat(emp1Balances.get(0).getRemaining()).isEqualTo(8);
        assertThat(emp1Balances.get(1).getLeaveType().getName()).isEqualTo("Sick Leave");

        LeaveBalance exact = leaveBalanceRepository
                .findByEmployee_EmployeeIdAndLeaveType_IdAndYear(emp1.getEmployeeId(), annual.getId(), 2027)
                .orElseThrow();
        assertThat(exact.getAllocated()).isEqualTo(12);
        assertThat(exact.getUsed()).isEqualTo(4);
    }
}
