package employee.managment.employee.dto;

import employee.managment.auth.Role;
import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.format.annotation.DateTimeFormat;

import java.math.BigDecimal;
import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
public class EmployeeForm {

    private Long employeeId;

    @NotNull(message = "Employee code is required")
    @Positive(message = "Employee code must be a positive number")
    private Integer employeeCode;

    @NotBlank(message = "First name cannot be empty")
    @Size(max = 100, message = "First name cannot exceed 100 characters")
    private String firstName;

    @Size(max = 100, message = "Last name cannot exceed 100 characters")
    private String lastName;

    @NotBlank(message = "Email cannot be empty")
    @Email(message = "Enter a valid email address")
    @Size(max = 255, message = "Email cannot exceed 255 characters")
    private String email;

    @NotBlank(message = "Phone number cannot be empty")
    @Pattern(
            regexp = "^[6-9][0-9]{9}$",
            message = "Phone number must be a valid 10 digit phone number"
    )
    private String phoneNo;

    @NotBlank(message = "Department cannot be empty")
    @Size(max = 100, message = "Department cannot exceed 100 characters")
    private String department;

    @NotBlank(message = "Designation cannot be empty")
    @Size(max = 100, message = "Designation cannot exceed 100 characters")
    private String designation;

    @NotNull(message = "Salary is required")
    @DecimalMin(value = "0.00", message = "Salary cannot be negative")
    @Digits(integer = 10, fraction = 2, message = "Salary must have at most 10 integer digits and 2 decimal places")
    private BigDecimal salary;

    @NotNull(message = "Joining date is required")
    @PastOrPresent(message = "Joining date cannot be in the future")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate joiningDate;

    private Long managerId;

    private Role role = Role.EMPLOYEE;

    public CreateEmployeeRequest toCreateRequest() {
        return new CreateEmployeeRequest(
                employeeCode, firstName, lastName, email, phoneNo,
                department, designation, salary, joiningDate, managerId, role
        );
    }

    public UpdateEmployeeRequest toUpdateRequest() {
        return new UpdateEmployeeRequest(
                employeeCode, firstName, lastName, email, phoneNo,
                department, designation, salary, joiningDate, managerId
        );
    }

    public static EmployeeForm fromResponse(EmployeeResponse response) {
        EmployeeForm form = new EmployeeForm();
        form.setEmployeeId(response.employeeId());
        form.setEmployeeCode(response.employeeCode());
        form.setFirstName(response.firstName());
        form.setLastName(response.lastName());
        form.setEmail(response.email());
        form.setPhoneNo(response.phoneNo());
        form.setDepartment(response.department());
        form.setDesignation(response.designation());
        form.setSalary(response.salary());
        form.setJoiningDate(response.joiningDate());
        form.setManagerId(response.managerId());
        return form;
    }
}
