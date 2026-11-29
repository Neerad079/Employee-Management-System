package employee.managment.employee.dto;

import employee.managment.auth.Role;

/**
 * Returned ONCE when HR creates a new employee so HR can securely share the
 * one-time temporary password. Regular GET endpoints never include credentials.
 */
public record CreatedEmployeeResponse(
        EmployeeResponse employee,
        String accountEmail,
        Role accountRole,
        String temporaryPassword,
        boolean mustChangePassword
) {
}
