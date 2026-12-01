package employee.managment.separation.dto;

import jakarta.validation.constraints.Size;

public record RejectSeparationRequest(
        @Size(max = 500, message = "HR comment cannot exceed 500 characters")
        String hrComment
) {
}
