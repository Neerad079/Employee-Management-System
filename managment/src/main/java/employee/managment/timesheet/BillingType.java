package employee.managment.timesheet;

/**
 * Whether hours are chargeable (paid or billed to a client) or not. Unpaid interns,
 * bench time and internal training are typically non-monetized.
 */
public enum BillingType {
    MONETIZED("Monetized"),
    NON_MONETIZED("Non-monetized");

    private final String displayName;

    BillingType(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
