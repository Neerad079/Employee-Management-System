package employee.managment.timesheet;

public enum WorkLocation {
    ON_SITE("On-site"),
    WFH("Work from home");

    private final String displayName;

    WorkLocation(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
