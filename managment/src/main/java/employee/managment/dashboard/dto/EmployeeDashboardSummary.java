package employee.managment.dashboard.dto;

import employee.managment.employee.dto.EmployeeResponse;
import employee.managment.leave.dto.HolidayResponse;
import employee.managment.leave.dto.LeaveBalanceResponse;
import employee.managment.separation.SeparationStatus;

import java.util.List;

public record EmployeeDashboardSummary(
        EmployeeResponse profile,
        List<LeaveBalanceResponse> leaveBalances,
        long pendingLeaveRequests,
        long onboardingTotalTasks,
        long onboardingVerifiedTasks,
        boolean hasOpenSeparation,
        SeparationStatus openSeparationStatus,
        List<HolidayResponse> upcomingHolidays
) {
}
