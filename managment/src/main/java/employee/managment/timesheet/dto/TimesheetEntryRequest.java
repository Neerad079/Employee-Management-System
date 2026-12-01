package employee.managment.timesheet.dto;

import employee.managment.timesheet.BillingType;
import employee.managment.timesheet.WorkLocation;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record TimesheetEntryRequest(
        @NotNull(message = "Work date is required")
        LocalDate workDate,

        @NotNull(message = "Project is required")
        Long projectId,

        @NotNull(message = "Hours are required")
        @DecimalMin(value = "0.25", message = "Log at least 0.25 hours")
        @DecimalMax(value = "24", message = "Hours cannot exceed 24")
        BigDecimal hours,

        @NotNull(message = "Work location is required")
        WorkLocation workLocation,

        @NotNull(message = "Choose monetized or non-monetized")
        BillingType billingType,

        @Size(max = 300, message = "Description must be at most 300 characters")
        String description
) {
}
