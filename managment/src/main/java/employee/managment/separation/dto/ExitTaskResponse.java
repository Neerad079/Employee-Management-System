package employee.managment.separation.dto;

import employee.managment.common.TaskOwner;
import employee.managment.common.TaskStatus;
import employee.managment.separation.SeparationStatus;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record ExitTaskResponse(
        Long id,
        Long separationRequestId,
        SeparationStatus separationStatus,
        Long employeeId,
        String employeeName,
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
