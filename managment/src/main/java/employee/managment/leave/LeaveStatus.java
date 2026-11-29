package employee.managment.leave;

import java.util.EnumSet;
import java.util.Set;

public enum LeaveStatus {
    PENDING("Pending"),
    APPROVED("Approved"),
    REJECTED("Rejected"),
    CANCELLED("Cancelled");

    private final String displayName;

    LeaveStatus(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public Set<LeaveStatus> allowedNextStatuses() {
        return switch (this) {
            case PENDING -> EnumSet.of(APPROVED, REJECTED, CANCELLED);
            case APPROVED, REJECTED, CANCELLED -> EnumSet.noneOf(LeaveStatus.class);
        };
    }

    public boolean canTransitionTo(LeaveStatus target) {
        return target != null && allowedNextStatuses().contains(target);
    }
}
