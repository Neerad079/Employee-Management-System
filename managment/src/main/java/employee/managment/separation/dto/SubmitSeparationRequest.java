package employee.managment.separation.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record SubmitSeparationRequest(
        @NotBlank(message = "Resignation reason is required")
        @Size(max = 500, message = "Reason cannot exceed 500 characters")
        String reason,

        @NotNull(message = "Requested last working day is required")
        LocalDate requestedLastDay
) {
}
