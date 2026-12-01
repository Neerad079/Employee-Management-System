package employee.managment.separation.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record AcceptSeparationRequest(
        @NotNull(message = "Approved last working day is required")
        LocalDate approvedLastDay,

        @Size(max = 500, message = "HR comment cannot exceed 500 characters")
        String hrComment
) {
}
