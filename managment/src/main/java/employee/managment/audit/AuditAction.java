package employee.managment.audit;

public enum AuditAction {
    LOGIN_SUCCESS("Login Success"),
    LOGIN_FAILURE("Login Failure"),
    PASSWORD_CHANGED("Password Changed"),
    EMPLOYEE_CREATED("Employee Created"),
    EMPLOYEE_STATUS_CHANGED("Employee Status Changed"),
    EMPLOYEE_DEACTIVATED("Employee Deactivated"),
    LEAVE_APPROVED("Leave Approved"),
    LEAVE_REJECTED("Leave Rejected"),
    LEAVE_CANCELLED("Leave Cancelled"),
    LEAVE_BALANCE_UPDATED("Leave Balance Updated"),
    LEAVE_BALANCE_BULK_GRANTED("Leave Balance Bulk Granted"),
    ONBOARDING_COMPLETED("Onboarding Completed"),
    SEPARATION_SUBMITTED("Separation Submitted"),
    SEPARATION_ACCEPTED("Separation Accepted"),
    SEPARATION_REJECTED("Separation Rejected"),
    SEPARATION_WITHDRAWN("Separation Withdrawn"),
    SEPARATION_COMPLETED("Separation Completed");

    private final String displayName;

    AuditAction(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
