package employee.managment.timesheet;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface TimesheetRepository extends JpaRepository<Timesheet, Long> {

    @EntityGraph(attributePaths = {"employee", "entries", "entries.project", "reviewedBy"})
    Optional<Timesheet> findWithDetailsByEmployee_EmployeeIdAndWeekStart(Long employeeId, LocalDate weekStart);

    Optional<Timesheet> findByEmployee_EmployeeIdAndWeekStart(Long employeeId, LocalDate weekStart);

    @EntityGraph(attributePaths = {"employee", "entries", "entries.project", "reviewedBy"})
    Optional<Timesheet> findWithDetailsById(Long id);

    @EntityGraph(attributePaths = {"employee", "entries", "entries.project"})
    List<Timesheet> findByWeekStart(LocalDate weekStart);

    long countByStatus(TimesheetStatus status);
}
