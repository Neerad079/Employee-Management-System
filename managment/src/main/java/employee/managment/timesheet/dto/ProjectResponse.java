package employee.managment.timesheet.dto;

import employee.managment.timesheet.BillingType;

public record ProjectResponse(
        Long id,
        String code,
        String name,
        String clientName,
        BillingType defaultBillingType,
        boolean active
) {

    public String label() {
        return code + " · " + name;
    }
}
