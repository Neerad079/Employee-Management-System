package employee.managment.leave.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
public class AllocateBalanceForm {

    @NotNull(message = "Employee is required")
    private Long employeeId;

    @NotNull(message = "Leave type is required")
    private Long leaveTypeId;

    @NotNull(message = "Year is required")
    @Min(value = 2000, message = "Year must be 2000 or later")
    @Max(value = 2100, message = "Year must be 2100 or earlier")
    private Integer year = LocalDate.now().getYear();

    @NotNull(message = "Allocated days are required")
    @Min(value = 0, message = "Allocated days cannot be negative")
    private Integer allocated;

    public AllocateBalanceRequest toRequest() {
        return new AllocateBalanceRequest(employeeId, leaveTypeId, year, allocated);
    }
}
