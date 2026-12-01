package employee.managment.timesheet.dto;

import employee.managment.timesheet.BillingType;
import employee.managment.timesheet.WorkLocation;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.format.annotation.DateTimeFormat;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Mutable form-backing bean for the "log time" form on the employee timesheet page. */
@Getter
@Setter
@NoArgsConstructor
public class TimesheetEntryForm {

    @NotNull(message = "Work date is required")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate workDate;

    @NotNull(message = "Project is required")
    private Long projectId;

    @NotNull(message = "Hours are required")
    @DecimalMin(value = "0.25", message = "Log at least 0.25 hours")
    @DecimalMax(value = "24", message = "Hours cannot exceed 24")
    private BigDecimal hours;

    @NotNull(message = "Work location is required")
    private WorkLocation workLocation = WorkLocation.ON_SITE;

    @NotNull(message = "Choose monetized or non-monetized")
    private BillingType billingType = BillingType.MONETIZED;

    @Size(max = 300, message = "Description must be at most 300 characters")
    private String description;

    public TimesheetEntryRequest toRequest() {
        return new TimesheetEntryRequest(workDate, projectId, hours, workLocation, billingType, description);
    }
}
