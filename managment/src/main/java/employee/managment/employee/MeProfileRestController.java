package employee.managment.employee;

import employee.managment.employee.dto.EmployeeResponse;
import employee.managment.employee.dto.UpdateMyPhoneRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/me/profile")
public class MeProfileRestController {

    private final EmployeeProfileService employeeProfileService;

    public MeProfileRestController(EmployeeProfileService employeeProfileService) {
        this.employeeProfileService = employeeProfileService;
    }

    @GetMapping
    public ResponseEntity<EmployeeResponse> getMyProfile() {
        return ResponseEntity.ok(employeeProfileService.getMyProfile());
    }

    @PatchMapping("/phone")
    public ResponseEntity<EmployeeResponse> updateMyPhone(@Valid @RequestBody UpdateMyPhoneRequest request) {
        return ResponseEntity.ok(employeeProfileService.updateMyPhone(request));
    }
}
