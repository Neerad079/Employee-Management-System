package employee.managment.leave.dto;

public record LeaveTypeResponse(
        Long id,
        String name,
        Integer yearlyQuota,
        boolean carryForward
) {
}
