package employee.managment.employee.dto;

import employee.managment.employee.EmployeeStatus;
import jakarta.validation.constraints.NotNull;

public record UpdateEmployeeStatusRequest(
        @NotNull(message = "Target status is required")
        EmployeeStatus status
) {
}
