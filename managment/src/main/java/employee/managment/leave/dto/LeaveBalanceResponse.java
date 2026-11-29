package employee.managment.leave.dto;

public record LeaveBalanceResponse(
        Long id,
        Long employeeId,
        Integer employeeCode,
        String employeeName,
        Long leaveTypeId,
        String leaveTypeName,
        Integer year,
        Integer allocated,
        Integer used,
        Integer remaining
) {
}
