package employee.managment.employee.dto;

import employee.managment.auth.Role;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDate;

public record CreateEmployeeRequest(
        @NotNull(message = "Employee code is required")
        @Positive(message = "Employee code must be a positive number")
        Integer employeeCode,

        @NotBlank(message = "First name cannot be empty")
        @Size(max = 100, message = "First name cannot exceed 100 characters")
        String firstName,

        @Size(max = 100, message = "Last name cannot exceed 100 characters")
        String lastName,

        @NotBlank(message = "Email cannot be empty")
        @Email(message = "Enter a valid email address")
        @Size(max = 255, message = "Email cannot exceed 255 characters")
        String email,

        @NotBlank(message = "Phone number cannot be empty")
        @Pattern(
                regexp = "^[6-9][0-9]{9}$",
                message = "Phone number must be a valid 10 digit phone number"
        )
        String phoneNo,

        @NotBlank(message = "Department cannot be empty")
        @Size(max = 100, message = "Department cannot exceed 100 characters")
        String department,

        @NotBlank(message = "Designation cannot be empty")
        @Size(max = 100, message = "Designation cannot exceed 100 characters")
        String designation,

        @NotNull(message = "Salary is required")
        @DecimalMin(value = "0.00", message = "Salary cannot be negative")
        @Digits(integer = 10, fraction = 2, message = "Salary must have at most 10 integer digits and 2 decimal places")
        BigDecimal salary,

        @NotNull(message = "Joining date is required")
        @PastOrPresent(message = "Joining date cannot be in the future")
        LocalDate joiningDate,

        Long managerId,

        Role role
) {
    public CreateEmployeeRequest(
            Integer employeeCode,
            String firstName,
            String lastName,
            String email,
            String phoneNo,
            String department,
            String designation,
            BigDecimal salary,
            LocalDate joiningDate,
            Long managerId) {
        this(employeeCode, firstName, lastName, email, phoneNo,
                department, designation, salary, joiningDate, managerId, Role.EMPLOYEE);
    }
}
