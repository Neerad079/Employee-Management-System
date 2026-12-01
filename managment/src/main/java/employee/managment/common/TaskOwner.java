package employee.managment.common;

public enum TaskOwner {
    EMPLOYEE("Employee"),
    HR("HR");

    private final String displayName;

    TaskOwner(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
