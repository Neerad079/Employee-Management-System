package employee.managment.leave;

import employee.managment.auth.UserAccount;
import employee.managment.employee.Employee;
import employee.managment.leave.dto.HolidayResponse;
import employee.managment.leave.dto.LeaveBalanceResponse;
import employee.managment.leave.dto.LeaveRequestResponse;
import employee.managment.leave.dto.LeaveTypeResponse;

public final class LeaveMapper {

    private LeaveMapper() {
    }

    public static HolidayResponse toHolidayResponse(Holiday holiday) {
        return new HolidayResponse(holiday.getId(), holiday.getHolidayDate(), holiday.getName());
    }

    public static LeaveTypeResponse toLeaveTypeResponse(LeaveType leaveType) {
        return new LeaveTypeResponse(
                leaveType.getId(),
                leaveType.getName(),
                leaveType.getYearlyQuota(),
                leaveType.isCarryForward()
        );
    }

    public static LeaveBalanceResponse toLeaveBalanceResponse(LeaveBalance balance) {
        Employee emp = balance.getEmployee();
        LeaveType type = balance.getLeaveType();
        return new LeaveBalanceResponse(
                balance.getId(),
                emp.getEmployeeId(),
                emp.getEmployeeCode(),
                emp.getFullName(),
                type.getId(),
                type.getName(),
                balance.getYear(),
                balance.getAllocated(),
                balance.getUsed(),
                balance.getRemaining()
        );
    }

    public static LeaveRequestResponse toLeaveRequestResponse(LeaveRequest request) {
        Employee emp = request.getEmployee();
        LeaveType type = request.getLeaveType();
        UserAccount reviewer = request.getReviewedBy();
        return new LeaveRequestResponse(
                request.getId(),
                emp.getEmployeeId(),
                emp.getEmployeeCode(),
                emp.getFullName(),
                emp.getDepartment(),
                type.getId(),
                type.getName(),
                request.getStartDate(),
                request.getEndDate(),
                request.getDays(),
                request.getReason(),
                request.getStatus(),
                reviewer != null ? reviewer.getId() : null,
                reviewer != null ? reviewer.getEmail() : null,
                request.getReviewerComment(),
                request.getCreatedAt(),
                request.getReviewedAt()
        );
    }
}
