package employee.managment.separation;

import java.util.EnumSet;
import java.util.Set;

public enum SeparationStatus {
    SUBMITTED("Submitted"),
    ACCEPTED("Accepted"),
    IN_CLEARANCE("In Clearance"),
    COMPLETED("Completed"),
    REJECTED("Rejected"),
    WITHDRAWN("Withdrawn");

    private final String displayName;

    SeparationStatus(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public boolean isOpen() {
        return this == SUBMITTED || this == ACCEPTED || this == IN_CLEARANCE;
    }

    public Set<SeparationStatus> allowedNextStatuses() {
        return switch (this) {
            case SUBMITTED -> EnumSet.of(ACCEPTED, REJECTED, WITHDRAWN);
            case ACCEPTED -> EnumSet.of(IN_CLEARANCE, WITHDRAWN);
            case IN_CLEARANCE -> EnumSet.of(COMPLETED, WITHDRAWN);
            case COMPLETED, REJECTED, WITHDRAWN -> EnumSet.noneOf(SeparationStatus.class);
        };
    }

    public boolean canTransitionTo(SeparationStatus target) {
        return target != null && allowedNextStatuses().contains(target);
    }
}
