package employee.managment.leave.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record AllocateBalanceRequest(
        @NotNull(message = "Employee is required")
        Long employeeId,

        @NotNull(message = "Leave type is required")
        Long leaveTypeId,

        @NotNull(message = "Year is required")
        @Min(value = 2000, message = "Year must be 2000 or later")
        @Max(value = 2100, message = "Year must be 2100 or earlier")
        Integer year,

        @NotNull(message = "Allocated days are required")
        @Min(value = 0, message = "Allocated days cannot be negative")
        Integer allocated
) {
}
