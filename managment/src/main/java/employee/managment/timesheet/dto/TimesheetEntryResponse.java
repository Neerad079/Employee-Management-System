package employee.managment.timesheet.dto;

import employee.managment.timesheet.BillingType;
import employee.managment.timesheet.WorkLocation;

import java.math.BigDecimal;
import java.time.LocalDate;

public record TimesheetEntryResponse(
        Long id,
        LocalDate workDate,
        Long projectId,
        String projectCode,
        String projectName,
        BigDecimal hours,
        WorkLocation workLocation,
        BillingType billingType,
        String description
) {

    public String hoursText() {
        return HoursFormat.format(hours);
    }
}
