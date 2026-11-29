package employee.managment.leave;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface LeaveBalanceRepository extends JpaRepository<LeaveBalance, Long> {

    @EntityGraph(attributePaths = {"employee", "leaveType"})
    List<LeaveBalance> findByEmployee_EmployeeIdAndYearOrderByLeaveType_NameAsc(Long employeeId, Integer year);

    @EntityGraph(attributePaths = {"employee", "leaveType"})
    List<LeaveBalance> findByYearOrderByEmployee_FirstNameAscLeaveType_NameAsc(Integer year);

    @EntityGraph(attributePaths = {"employee", "leaveType"})
    Optional<LeaveBalance> findByEmployee_EmployeeIdAndLeaveType_IdAndYear(
            Long employeeId, Long leaveTypeId, Integer year);

    boolean existsByLeaveType_Id(Long leaveTypeId);
}
