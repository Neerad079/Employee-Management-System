package employee.managment.employee;

import java.util.EnumSet;
import java.util.Set;

public enum EmployeeStatus {
    ONBOARDING("Onboarding"),
    ACTIVE("Active"),
    NOTICE_PERIOD("Notice Period"),
    EXITED("Exited");

    private final String displayName;

    EmployeeStatus(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public Set<EmployeeStatus> allowedNextStatuses() {
        return switch (this) {
            case ONBOARDING -> EnumSet.of(ACTIVE);
            case ACTIVE -> EnumSet.of(NOTICE_PERIOD);
            case NOTICE_PERIOD -> EnumSet.of(ACTIVE, EXITED);
            case EXITED -> EnumSet.noneOf(EmployeeStatus.class);
        };
    }

    public boolean canTransitionTo(EmployeeStatus target) {
        return target != null && allowedNextStatuses().contains(target);
    }
}
