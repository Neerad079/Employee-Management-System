package employee.managment.timesheet;

/**
 * Weekly timesheet workflow.
 * <pre>
 * DRAFT --submit--> SUBMITTED --approve--> APPROVED (final)
 *                       |
 *                       +--reject--> REJECTED --(edit + resubmit)--> SUBMITTED
 * </pre>
 */
public enum TimesheetStatus {
    DRAFT("Draft"),
    SUBMITTED("Submitted"),
    APPROVED("Approved"),
    REJECTED("Returned");

    private final String displayName;

    TimesheetStatus(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    /** Employees may add or remove entries only while the sheet is a draft or was returned by HR. */
    public boolean isEditable() {
        return this == DRAFT || this == REJECTED;
    }

    public boolean canReview() {
        return this == SUBMITTED;
    }
}
