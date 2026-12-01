package employee.managment.onboarding.dto;

import employee.managment.common.TaskOwner;
import employee.managment.common.TaskStatus;
import employee.managment.employee.EmployeeStatus;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record OnboardingTaskResponse(
        Long id,
        Long employeeId,
        String employeeName,
        EmployeeStatus employeeStatus,
        String title,
        String description,
        TaskOwner owner,
        TaskStatus status,
        LocalDate dueDate,
        LocalDateTime completedAt,
        Long verifiedByUserId,
        String verifiedByEmail
) {
}
