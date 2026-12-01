package employee.managment.separation.dto;

import employee.managment.employee.EmployeeStatus;
import employee.managment.separation.SeparationStatus;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record SeparationRequestResponse(
        Long id,
        Long employeeId,
        Integer employeeCode,
        String employeeName,
        String department,
        EmployeeStatus employeeStatus,
        String reason,
        LocalDate requestedLastDay,
        LocalDate approvedLastDay,
        SeparationStatus status,
        String hrComment,
        LocalDateTime createdAt,
        LocalDateTime decidedAt
) {
}
