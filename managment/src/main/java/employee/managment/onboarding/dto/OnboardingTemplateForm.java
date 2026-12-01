package employee.managment.onboarding.dto;

import employee.managment.common.TaskOwner;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class OnboardingTemplateForm {

    private Long id;

    @NotBlank(message = "Task title is required")
    @Size(max = 150, message = "Task title cannot exceed 150 characters")
    private String title;

    @Size(max = 500, message = "Description cannot exceed 500 characters")
    private String description;

    @NotNull(message = "Task owner is required")
    private TaskOwner owner = TaskOwner.EMPLOYEE;

    @NotNull(message = "Due after days is required")
    @Min(value = 0, message = "Due after days cannot be negative")
    private Integer dueAfterDays = 1;

    public OnboardingTemplateRequest toRequest() {
        return new OnboardingTemplateRequest(title, description, owner, dueAfterDays);
    }
}
