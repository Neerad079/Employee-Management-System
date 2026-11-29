package employee.managment.employee.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record UpdateMyPhoneRequest(
        @NotBlank(message = "Phone number cannot be empty")
        @Pattern(
                regexp = "^[6-9][0-9]{9}$",
                message = "Phone number must be a valid 10 digit phone number"
        )
        String phoneNo
) {
}
