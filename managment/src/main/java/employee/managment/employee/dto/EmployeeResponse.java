package employee.managment.employee.dto;

import employee.managment.employee.EmployeeStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record EmployeeResponse(
        Long employeeId,
        Integer employeeCode,
        String firstName,
        String lastName,
        String email,
        String phoneNo,
        String department,
        String designation,
        BigDecimal salary,
        LocalDate joiningDate,
        EmployeeStatus status,
        Long managerId,
        String managerName,
        LocalDate exitDate,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
    public String fullName() {
        if (lastName == null || lastName.isBlank()) {
            return firstName;
        }
        return firstName + " " + lastName;
    }
}
