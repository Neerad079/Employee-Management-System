package employee.managment.leave;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface LeaveRequestRepository extends JpaRepository<LeaveRequest, Long> {

    @EntityGraph(attributePaths = {"employee", "leaveType", "reviewedBy"})
    Optional<LeaveRequest> findWithDetailsById(Long id);

    @EntityGraph(attributePaths = {"employee", "leaveType", "reviewedBy"})
    List<LeaveRequest> findByEmployee_EmployeeIdOrderByCreatedAtDesc(Long employeeId);

    @EntityGraph(attributePaths = {"employee", "leaveType", "reviewedBy"})
    List<LeaveRequest> findByStatusOrderByCreatedAtAsc(LeaveStatus status);

    @EntityGraph(attributePaths = {"employee", "leaveType", "reviewedBy"})
    List<LeaveRequest> findAllByOrderByCreatedAtDesc();

    List<LeaveRequest> findByEmployee_EmployeeIdAndStatus(Long employeeId, LeaveStatus status);

    long countByStatus(LeaveStatus status);

    long countByEmployee_EmployeeIdAndStatus(Long employeeId, LeaveStatus status);

    @Query("SELECT COUNT(lr) > 0 FROM LeaveRequest lr " +
            "WHERE lr.employee.employeeId = :employeeId " +
            "AND lr.status IN :statuses " +
            "AND lr.startDate <= :endDate " +
            "AND lr.endDate >= :startDate")
    boolean existsOverlappingRequest(
            @Param("employeeId") Long employeeId,
            @Param("statuses") Collection<LeaveStatus> statuses,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate
    );

    boolean existsByLeaveType_Id(Long leaveTypeId);
}
