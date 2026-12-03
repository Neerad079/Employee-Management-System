package employee.managment.timesheet.dto;

import employee.managment.employee.EmployeeStatus;
import employee.managment.timesheet.TimesheetStatus;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * A full week of one employee's timesheet. {@code timesheetId} is null when nothing has been
 * logged for the week yet (the sheet is then shown as an unsaved draft).
 */
public record TimesheetWeekResponse(
        Long timesheetId,
        Long employeeId,
        Integer employeeCode,
        String employeeName,
        EmployeeStatus employeeStatus,
        LocalDate weekStart,
        LocalDate weekEnd,
        TimesheetStatus status,
        List<TimesheetEntryResponse> entries,
        List<DayTotal> days,
        HoursBreakdown totals,
        LocalDateTime submittedAt,
        String reviewedByEmail,
        LocalDateTime reviewedAt,
        String reviewerComment
) {

    public boolean editable() {
        return status.isEditable();
    }

    public boolean canSubmit() {
        return status.isEditable() && !entries.isEmpty();
    }

    public boolean persisted() {
        return timesheetId != null;
    }

    public LocalDate previousWeek() {
        return weekStart.minusWeeks(1);
    }

    public LocalDate nextWeek() {
        return weekStart.plusWeeks(1);
    }
}
