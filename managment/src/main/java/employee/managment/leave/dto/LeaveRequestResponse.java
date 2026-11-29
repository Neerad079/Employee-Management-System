package employee.managment.leave.dto;

import employee.managment.leave.LeaveStatus;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record LeaveRequestResponse(
        Long id,
        Long employeeId,
        Integer employeeCode,
        String employeeName,
        String department,
        Long leaveTypeId,
        String leaveTypeName,
        LocalDate startDate,
        LocalDate endDate,
        Integer days,
        String reason,
        LeaveStatus status,
        Long reviewedByUserId,
        String reviewedByEmail,
        String reviewerComment,
        LocalDateTime createdAt,
        LocalDateTime reviewedAt
) {
}
