package employee.managment.dashboard.dto;

import employee.managment.audit.dto.AuditLogResponse;
import employee.managment.leave.dto.HolidayResponse;

import java.util.List;

public record HrDashboardSummary(
        long totalEmployees,
        long activeEmployees,
        long onboardingEmployees,
        long noticePeriodEmployees,
        long exitedEmployees,
        long pendingLeaveRequests,
        long openSeparations,
        List<HolidayResponse> upcomingHolidays,
        List<AuditLogResponse> recentAuditLogs
) {
}
