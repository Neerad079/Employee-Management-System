package employee.managment.onboarding.dto;

import employee.managment.common.TaskOwner;

public record OnboardingTemplateResponse(
        Long id,
        String title,
        String description,
        TaskOwner owner,
        Integer dueAfterDays
) {
}
