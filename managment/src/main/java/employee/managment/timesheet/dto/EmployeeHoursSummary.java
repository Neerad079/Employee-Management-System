package employee.managment.timesheet.dto;

import java.time.YearMonth;

/** Hours an employee logged in a calendar month, shown on the HR employee profile for payroll. */
public record EmployeeHoursSummary(
        YearMonth month,
        HoursBreakdown logged,
        HoursBreakdown approved
) {

    public String monthLabel() {
        return month.getMonth().getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.ENGLISH)
                + " " + month.getYear();
    }
}
