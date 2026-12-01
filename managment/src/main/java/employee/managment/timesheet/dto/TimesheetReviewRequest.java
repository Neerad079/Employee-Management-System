package employee.managment.timesheet.dto;

import jakarta.validation.constraints.Size;

/** HR decision payload. A comment is optional when approving and required when returning a sheet. */
public record TimesheetReviewRequest(
        @Size(max = 500, message = "Comment must be at most 500 characters")
        String comment
) {
}
