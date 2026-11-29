package employee.managment.leave.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class LeaveTypeForm {

    private Long id;

    @NotBlank(message = "Leave type name is required")
    @Size(max = 100, message = "Leave type name cannot exceed 100 characters")
    private String name;

    @NotNull(message = "Yearly quota is required")
    @Min(value = 0, message = "Yearly quota cannot be negative")
    private Integer yearlyQuota;

    private boolean carryForward;

    public LeaveTypeRequest toRequest() {
        return new LeaveTypeRequest(name, yearlyQuota, carryForward);
    }
}
