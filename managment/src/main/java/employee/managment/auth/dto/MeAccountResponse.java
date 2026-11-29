package employee.managment.auth.dto;

import employee.managment.auth.Role;

public record MeAccountResponse(
        Long userId,
        String email,
        Role role,
        Long employeeId,
        boolean mustChangePassword
) {
}
