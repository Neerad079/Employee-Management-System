package employee.managment.timesheet;

import employee.managment.employee.Employee;
import employee.managment.timesheet.dto.DayTotal;
import employee.managment.timesheet.dto.HoursBreakdown;
import employee.managment.timesheet.dto.ProjectResponse;
import employee.managment.timesheet.dto.TimesheetEntryResponse;
import employee.managment.timesheet.dto.TimesheetWeekResponse;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

final class TimesheetMapper {

    private TimesheetMapper() {
    }

    static ProjectResponse toProjectResponse(Project project) {
        return new ProjectResponse(
                project.getId(),
                project.getCode(),
                project.getName(),
                project.getClientName(),
                project.getDefaultBillingType(),
                project.isActive()
        );
    }

    static TimesheetEntryResponse toEntryResponse(TimesheetEntry entry) {
        Project project = entry.getProject();
        return new TimesheetEntryResponse(
                entry.getId(),
                entry.getWorkDate(),
                project.getId(),
                project.getCode(),
                project.getName(),
                entry.getHours(),
                entry.getWorkLocation(),
                entry.getBillingType(),
                entry.getDescription()
        );
    }

    static TimesheetWeekResponse toWeekResponse(Timesheet sheet, LocalDate today) {
        Employee employee = sheet.getEmployee();
        List<TimesheetEntry> entries = sheet.getEntries();
        return new TimesheetWeekResponse(
                sheet.getId(),
                employee.getEmployeeId(),
                employee.getEmployeeCode(),
                employee.getFullName(),
                employee.getStatus(),
                sheet.getWeekStart(),
                sheet.getWeekEnd(),
                sheet.getStatus(),
                entries.stream().map(TimesheetMapper::toEntryResponse).toList(),
                dayTotals(sheet.getWeekStart(), entries, today),
                HoursBreakdown.of(entries),
                sheet.getSubmittedAt(),
                sheet.getReviewedBy() != null ? sheet.getReviewedBy().getEmail() : null,
                sheet.getReviewedAt(),
                sheet.getReviewerComment()
        );
    }

    /** An empty, unsaved draft for a week where nothing has been logged yet. */
    static TimesheetWeekResponse emptyWeek(Employee employee, LocalDate weekStart, LocalDate today) {
        return new TimesheetWeekResponse(
                null,
                employee.getEmployeeId(),
                employee.getEmployeeCode(),
                employee.getFullName(),
                employee.getStatus(),
                weekStart,
                weekStart.plusDays(6),
                TimesheetStatus.DRAFT,
                List.of(),
                dayTotals(weekStart, List.of(), today),
                HoursBreakdown.ZERO,
                null,
                null,
                null,
                null
        );
    }

    static List<DayTotal> dayTotals(LocalDate weekStart, List<TimesheetEntry> entries, LocalDate today) {
        List<DayTotal> days = new ArrayList<>(7);
        for (int i = 0; i < 7; i++) {
            LocalDate date = weekStart.plusDays(i);
            BigDecimal sum = entries.stream()
                    .filter(e -> e.getWorkDate().equals(date))
                    .map(TimesheetEntry::getHours)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            days.add(new DayTotal(date, sum, date.equals(today)));
        }
        return days;
    }
}
