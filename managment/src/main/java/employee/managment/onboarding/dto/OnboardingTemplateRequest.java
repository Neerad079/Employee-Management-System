package employee.managment.onboarding.dto;

import employee.managment.common.TaskOwner;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record OnboardingTemplateRequest(
        @NotBlank(message = "Task title is required")
        @Size(max = 150, message = "Task title cannot exceed 150 characters")
        String title,

        @Size(max = 500, message = "Description cannot exceed 500 characters")
        String description,

        @NotNull(message = "Task owner is required")
        TaskOwner owner,

        @NotNull(message = "Due after days is required")
        @Min(value = 0, message = "Due after days cannot be negative")
        Integer dueAfterDays
) {
}
