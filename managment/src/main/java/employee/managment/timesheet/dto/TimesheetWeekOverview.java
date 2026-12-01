package employee.managment.timesheet.dto;

import employee.managment.timesheet.TimesheetStatus;

import java.time.LocalDate;
import java.util.List;

/** HR roll-up of every employee's hours for one week. */
public record TimesheetWeekOverview(
        LocalDate weekStart,
        LocalDate weekEnd,
        List<TimesheetWeekRow> rows,
        HoursBreakdown totals,
        long pendingApprovalCount
) {

    public long countWithStatus(TimesheetStatus status) {
        return rows.stream().filter(r -> r.status() == status).count();
    }

    public long notStartedCount() {
        return rows.stream().filter(TimesheetWeekRow::notStarted).count();
    }

    public long draftCount() {
        return countWithStatus(TimesheetStatus.DRAFT) + countWithStatus(TimesheetStatus.REJECTED);
    }

    public long submittedCount() {
        return countWithStatus(TimesheetStatus.SUBMITTED);
    }

    public long approvedCount() {
        return countWithStatus(TimesheetStatus.APPROVED);
    }

    public LocalDate previousWeek() {
        return weekStart.minusWeeks(1);
    }

    public LocalDate nextWeek() {
        return weekStart.plusWeeks(1);
    }
}
