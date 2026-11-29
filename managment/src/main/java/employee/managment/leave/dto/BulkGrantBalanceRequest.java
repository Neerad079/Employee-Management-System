package employee.managment.leave.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record BulkGrantBalanceRequest(
        @NotNull(message = "Leave type is required")
        Long leaveTypeId,

        @NotNull(message = "Year is required")
        @Min(value = 2000, message = "Year must be 2000 or later")
        @Max(value = 2100, message = "Year must be 2100 or earlier")
        Integer year,

        @NotNull(message = "Days to grant are required")
        @Min(value = 1, message = "Days to grant must be at least 1")
        Integer days
) {
}
