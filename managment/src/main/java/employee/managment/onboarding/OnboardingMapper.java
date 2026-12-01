package employee.managment.onboarding;

import employee.managment.auth.UserAccount;
import employee.managment.employee.Employee;
import employee.managment.onboarding.dto.OnboardingTaskResponse;
import employee.managment.onboarding.dto.OnboardingTemplateResponse;

public final class OnboardingMapper {

    private OnboardingMapper() {
    }

    public static OnboardingTemplateResponse toTemplateResponse(OnboardingTaskTemplate template) {
        return new OnboardingTemplateResponse(
                template.getId(),
                template.getTitle(),
                template.getDescription(),
                template.getOwner(),
                template.getDueAfterDays()
        );
    }

    public static OnboardingTaskResponse toTaskResponse(OnboardingTask task) {
        Employee emp = task.getEmployee();
        UserAccount verifier = task.getVerifiedBy();
        return new OnboardingTaskResponse(
                task.getId(),
                emp.getEmployeeId(),
                emp.getFullName(),
                emp.getStatus(),
                task.getTitle(),
                task.getDescription(),
                task.getOwner(),
                task.getStatus(),
                task.getDueDate(),
                task.getCompletedAt(),
                verifier != null ? verifier.getId() : null,
                verifier != null ? verifier.getEmail() : null
        );
    }
}
