package employee.managment.leave.dto;

import jakarta.validation.constraints.Size;

public record LeaveDecisionRequest(
        @Size(max = 500, message = "Comment cannot exceed 500 characters")
        String comment
) {
}
