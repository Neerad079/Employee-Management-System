package employee.managment.common;

import java.util.EnumSet;
import java.util.Set;

public enum TaskStatus {
    PENDING("Pending"),
    DONE("Done"),
    VERIFIED("Verified");

    private final String displayName;

    TaskStatus(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public Set<TaskStatus> allowedNextStatuses() {
        return switch (this) {
            case PENDING -> EnumSet.of(DONE);
            case DONE -> EnumSet.of(VERIFIED);
            case VERIFIED -> EnumSet.noneOf(TaskStatus.class);
        };
    }

    public boolean canTransitionTo(TaskStatus target) {
        return target != null && allowedNextStatuses().contains(target);
    }
}
