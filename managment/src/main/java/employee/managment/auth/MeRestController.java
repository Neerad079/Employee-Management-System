package employee.managment.auth;

import employee.managment.auth.dto.MeAccountResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/me")
public class MeRestController {

    private final CurrentUserService currentUserService;

    public MeRestController(CurrentUserService currentUserService) {
        this.currentUserService = currentUserService;
    }

    @GetMapping("/account")
    public ResponseEntity<MeAccountResponse> getMyAccount() {
        CustomUserDetails user = currentUserService.getCurrentUser();
        return ResponseEntity.ok(new MeAccountResponse(
                user.getUserId(),
                user.getEmail(),
                user.getRole(),
                user.getEmployeeId(),
                user.isMustChangePassword()
        ));
    }
}
