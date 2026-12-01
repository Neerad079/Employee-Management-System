package employee.managment.separation.dto;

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
public class SubmitSeparationForm {

    @NotBlank(message = "Resignation reason is required")
    @Size(max = 500, message = "Reason cannot exceed 500 characters")
    private String reason;

    @NotNull(message = "Requested last working day is required")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate requestedLastDay;

    public SubmitSeparationRequest toRequest() {
        return new SubmitSeparationRequest(reason, requestedLastDay);
    }
}
