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
public class BulkGrantForm {

    @NotNull(message = "Leave type is required")
    private Long leaveTypeId;

    @NotNull(message = "Year is required")
    @Min(value = 2000, message = "Year must be 2000 or later")
    @Max(value = 2100, message = "Year must be 2100 or earlier")
    private Integer year = LocalDate.now().getYear();

    @NotNull(message = "Days to grant are required")
    @Min(value = 1, message = "Days to grant must be at least 1")
    private Integer days;

    public BulkGrantBalanceRequest toRequest() {
        return new BulkGrantBalanceRequest(leaveTypeId, year, days);
    }
}
