package employee.managment.timesheet.dto;

import employee.managment.employee.EmployeeStatus;
import employee.managment.timesheet.TimesheetStatus;

/** One employee's line in the HR weekly roll-up. {@code status} is null when nothing was logged. */
public record TimesheetWeekRow(
        Long employeeId,
        Integer employeeCode,
        String employeeName,
        EmployeeStatus employeeStatus,
        Long timesheetId,
        TimesheetStatus status,
        HoursBreakdown totals
) {

    public boolean notStarted() {
        return status == null;
    }
}
