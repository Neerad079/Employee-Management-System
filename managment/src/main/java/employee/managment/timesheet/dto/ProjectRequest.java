package employee.managment.timesheet.dto;

import employee.managment.timesheet.BillingType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ProjectRequest(
        @NotBlank(message = "Project code is required")
        @Size(max = 30, message = "Code must be at most 30 characters")
        @Pattern(regexp = "^[A-Za-z0-9][A-Za-z0-9_-]*$", message = "Use letters, numbers, '-' or '_' only")
        String code,

        @NotBlank(message = "Project name is required")
        @Size(max = 150, message = "Name must be at most 150 characters")
        String name,

        @Size(max = 150, message = "Client must be at most 150 characters")
        String clientName,

        @NotNull(message = "Default billing type is required")
        BillingType defaultBillingType
) {
}
