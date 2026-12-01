package employee.managment.timesheet;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface TimesheetEntryRepository extends JpaRepository<TimesheetEntry, Long> {

    @EntityGraph(attributePaths = {"timesheet", "project"})
    List<TimesheetEntry> findByTimesheet_Employee_EmployeeIdAndWorkDateBetween(
            Long employeeId, LocalDate from, LocalDate to);
}
