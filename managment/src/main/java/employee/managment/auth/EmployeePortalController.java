package employee.managment.auth;

import employee.managment.employee.EmployeeProfileService;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

@Controller
@RequestMapping("/ui/me")
public class EmployeePortalController {

    private final EmployeeProfileService employeeProfileService;

    public EmployeePortalController(EmployeeProfileService employeeProfileService) {
        this.employeeProfileService = employeeProfileService;
    }

    @GetMapping("/dashboard")
    public String employeeDashboard(Authentication authentication, Model model) {
        model.addAttribute("userEmail", authentication.getName());
        if (authentication.getPrincipal() instanceof CustomUserDetails customUser
                && customUser.getEmployeeId() != null) {
            model.addAttribute("profile", employeeProfileService.getMyProfile());
        }
        return "me/dashboard";
    }
}
