package employee.managment.onboarding.dto;

import employee.managment.employee.EmployeeStatus;

import java.time.LocalDate;

public record EmployeeOnboardingSummary(
        Long employeeId,
        Integer employeeCode,
        String employeeName,
        String department,
        LocalDate joiningDate,
        EmployeeStatus employeeStatus,
        long totalTasks,
        long doneOrVerifiedTasks,
        long verifiedTasks
) {
    public int verifiedPercent() {
        if (totalTasks <= 0) {
            return 0;
        }
        return (int) Math.round((verifiedTasks * 100.0) / totalTasks);
    }
}
