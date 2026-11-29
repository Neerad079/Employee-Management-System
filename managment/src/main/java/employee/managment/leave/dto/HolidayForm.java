package employee.managment.leave.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
public class HolidayForm {

    private Long id;

    @NotNull(message = "Holiday date is required")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate holidayDate;

    @NotBlank(message = "Holiday name is required")
    @Size(max = 150, message = "Holiday name cannot exceed 150 characters")
    private String name;

    public HolidayRequest toRequest() {
        return new HolidayRequest(holidayDate, name);
    }
}
