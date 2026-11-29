package employee.managment.employee.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class UpdateMyPhoneForm {

    @NotBlank(message = "Phone number cannot be empty")
    @Pattern(
            regexp = "^[6-9][0-9]{9}$",
            message = "Phone number must be a valid 10 digit phone number"
    )
    private String phoneNo;

    public UpdateMyPhoneForm(String phoneNo) {
        this.phoneNo = phoneNo;
    }

    public UpdateMyPhoneRequest toRequest() {
        return new UpdateMyPhoneRequest(phoneNo);
    }
}
